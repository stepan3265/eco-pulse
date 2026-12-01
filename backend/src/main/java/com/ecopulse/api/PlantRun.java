package com.ecopulse.api;

import com.ecopulse.monitoring.AlertEvent;
import com.ecopulse.monitoring.Level;
import com.ecopulse.monitoring.MonitoringEngine;
import com.ecopulse.simulation.BoilerSpec;
import com.ecopulse.simulation.BoilerTelemetry;
import com.ecopulse.simulation.NmuNotice;
import com.ecopulse.simulation.PlantSimulator;
import com.ecopulse.simulation.Scenario;
import com.ecopulse.simulation.TelemetryBatch;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Симуляция одной площадки: свой симулятор, свой движок мониторинга, своя история для графиков.
 * Потокобезопасность обеспечивает {@link SimulationService}: он вызывает методы под своей блокировкой.
 */
class PlantRun {

    private static final int MAX_EVENTS = 200;

    private final Plant plant;
    private PlantSimulator simulator;
    private MonitoringEngine engine;
    private TelemetryBatch last;
    private final List<DashboardDto.HistoryPoint> history = new ArrayList<>();

    PlantRun(Plant plant) {
        this.plant = plant;
        reset();
    }

    Plant plant() {
        return plant;
    }

    boolean isFinished() {
        return simulator.isFinished();
    }

    void step() {
        if (simulator.isFinished()) {
            return;
        }
        last = simulator.tick();
        engine.ingest(last);
        history.add(toHistoryPoint(last));
    }

    void reset() {
        simulator = new PlantSimulator(plant.seed());
        engine = new MonitoringEngine(Scenario.BOILERS);
        history.clear();
        last = null;
        step();
    }

    DashboardDto snapshot(boolean running, int ticksPerSecond) {
        List<DashboardDto.Boiler> boilers = new ArrayList<>();
        for (BoilerTelemetry t : last.boilers()) {
            BoilerSpec spec = spec(t.boilerId());
            boilers.add(new DashboardDto.Boiler(
                    spec.id(), spec.name(), spec.sourceName(), spec.ratedMw(),
                    t.plannedLoadMw(), t.actualLoadMw(),
                    reduction(t.boilerId(), last),
                    t.concentrationMg(), spec.limitMg()));
        }
        List<AlertEvent> events = engine.events();
        List<AlertEvent> recent = new ArrayList<>(events.subList(Math.max(0, events.size() - MAX_EVENTS), events.size()));
        Collections.reverse(recent);

        return new DashboardDto(
                plant.id(), last.time(), running, simulator.isFinished(), ticksPerSecond,
                nmu(last), last.network(), boilers, engine.statuses(), recent, List.copyOf(history));
    }

    /** Коротко для карты: где площадка и насколько там всё плохо. */
    PlantSummaryDto summary() {
        var statuses = engine.statuses();
        return new PlantSummaryDto(
                plant.id(), plant.name(), plant.city(), plant.lat(), plant.lon(),
                PlantSummaryDto.worst(statuses),
                PlantSummaryDto.count(statuses, Level.CRITICAL),
                PlantSummaryDto.count(statuses, Level.WARNING),
                nmu(last).phase());
    }

    private DashboardDto.HistoryPoint toHistoryPoint(TelemetryBatch batch) {
        Map<Integer, DashboardDto.BoilerPoint> points = new LinkedHashMap<>();
        for (BoilerTelemetry t : batch.boilers()) {
            points.put(t.boilerId(), new DashboardDto.BoilerPoint(
                    t.actualLoadMw(), t.plannedLoadMw(), t.concentrationMg(), reduction(t.boilerId(), batch)));
        }
        var n = batch.network();
        return new DashboardDto.HistoryPoint(batch.time(), n.outdoorTempC(), n.returnTempC(),
                n.returnScheduleTempC(), n.indoorTempEstimateC(), points);
    }

    private Double reduction(int boilerId, TelemetryBatch batch) {
        NmuNotice nmu = batch.nmuNotice();
        if (nmu == null || !batch.time().isBefore(nmu.to())) {
            return null;
        }
        return engine.nmuReductionPct(boilerId, batch.time(), nmu).orElse(null);
    }

    private static DashboardDto.Nmu nmu(TelemetryBatch batch) {
        NmuNotice n = Scenario.NMU;
        DashboardDto.NmuPhase phase;
        if (batch.nmuNotice() == null) {
            phase = DashboardDto.NmuPhase.NONE;
        } else if (batch.time().isBefore(n.from())) {
            phase = DashboardDto.NmuPhase.ANNOUNCED;
        } else if (n.isActiveAt(batch.time())) {
            phase = DashboardDto.NmuPhase.ACTIVE;
        } else {
            phase = DashboardDto.NmuPhase.ENDED;
        }
        if (phase == DashboardDto.NmuPhase.NONE) {
            return new DashboardDto.Nmu(phase, null, null, null, 0, 0);
        }
        return new DashboardDto.Nmu(phase, n.announcedAt(), n.from(), n.to(), n.regime(), n.requiredReductionPct());
    }

    private static BoilerSpec spec(int id) {
        return Scenario.BOILERS.stream().filter(b -> b.id() == id).findFirst().orElseThrow();
    }
}
