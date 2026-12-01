package com.ecopulse.api;

import com.ecopulse.monitoring.AlertEvent;
import com.ecopulse.monitoring.Status;
import com.ecopulse.simulation.NetworkTelemetry;
import com.ecopulse.simulation.Pollutant;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** Всё, что нужно дашборду, одним ответом. */
public record DashboardDto(
        String plantId,
        LocalDateTime time,
        boolean running,
        boolean finished,
        int ticksPerSecond,
        Nmu nmu,
        NetworkTelemetry network,
        List<Boiler> boilers,
        List<Status> statuses,
        List<AlertEvent> events,
        List<HistoryPoint> history
) {

    public enum NmuPhase { NONE, ANNOUNCED, ACTIVE, ENDED }

    public record Nmu(
            NmuPhase phase,
            LocalDateTime announcedAt,
            LocalDateTime from,
            LocalDateTime to,
            int regime,
            double requiredReductionPct
    ) {
    }

    public record Boiler(
            int id,
            String name,
            String sourceName,
            double ratedMw,
            double plannedLoadMw,
            double actualLoadMw,
            Double reductionPct,
            Map<Pollutant, Double> concentrationMg,
            Map<Pollutant, Double> limitMg
    ) {
    }

    public record HistoryPoint(
            LocalDateTime time,
            double outdoorTempC,
            double returnTempC,
            double returnScheduleTempC,
            double indoorTempC,
            Map<Integer, BoilerPoint> boilers
    ) {
    }

    public record BoilerPoint(
            double actualLoadMw,
            double plannedLoadMw,
            Map<Pollutant, Double> concentrationMg,
            Double reductionPct
    ) {
    }
}
