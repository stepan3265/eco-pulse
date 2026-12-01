package com.ecopulse.api;

import com.ecopulse.monitoring.AlertEvent;
import com.ecopulse.monitoring.MonitoringEngine;
import com.ecopulse.simulation.BoilerSpec;
import com.ecopulse.simulation.BoilerTelemetry;
import com.ecopulse.simulation.NmuNotice;
import com.ecopulse.simulation.PlantSimulator;
import com.ecopulse.simulation.Scenario;
import com.ecopulse.simulation.TelemetryBatch;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Крутит симуляцию в реальном времени: каждую секунду выполняет N шагов по 5 модельных минут,
 * отдаёт показания движку мониторинга и хранит историю для графиков.
 */
@Service
public class SimulationService {

    private static final long SEED = 42;
    private static final int MAX_EVENTS = 200;

    private PlantSimulator simulator;
    private MonitoringEngine engine;
    private TelemetryBatch last;
    private final List<DashboardDto.HistoryPoint> history = new ArrayList<>();

    private boolean running = true;
    private int ticksPerSecond;
    private long lastTickAt = 0;

    public SimulationService(@Value("${ecopulse.simulation.ticks-per-second:1}") int ticksPerSecond) {
        this.ticksPerSecond = ticksPerSecond;
        reset();
    }

    @Scheduled(fixedRate = 50)
    public synchronized void onTimer() {
        if (!running || simulator.isFinished()) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastTickAt >= 1000L / ticksPerSecond) {
            lastTickAt = now;
            step();
        }
    }

    public synchronized void step() {
        if (simulator.isFinished()) {
            return;
        }
        last = simulator.tick();
        engine.ingest(last);
        history.add(toHistoryPoint(last));
    }

    public synchronized void reset() {
        simulator = new PlantSimulator(SEED);
        engine = new MonitoringEngine(Scenario.BOILERS);
        history.clear();
        last = null;
        step();
    }

    public synchronized void setRunning(boolean running) {
        this.running = running;
    }

    public synchronized void setTicksPerSecond(int value) {
        this.ticksPerSecond = Math.max(1, Math.min(20, value));
    }

    public synchronized DashboardDto snapshot() {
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
        java.util.Collections.reverse(recent);

        return new DashboardDto(
                last.time(), running, simulator.isFinished(), ticksPerSecond,
                nmu(last), last.network(), boilers, engine.statuses(), recent, List.copyOf(history));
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
