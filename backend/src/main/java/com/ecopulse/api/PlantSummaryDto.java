package com.ecopulse.api;

import com.ecopulse.monitoring.Level;
import com.ecopulse.monitoring.Status;

import java.util.List;

/** Площадка на карте: координаты и сводка статусов. */
public record PlantSummaryDto(
        String id,
        String name,
        String city,
        double lat,
        double lon,
        Level level,
        long criticalCount,
        long warningCount,
        DashboardDto.NmuPhase nmuPhase
) {

    /** Самый тяжёлый уровень среди статусов; если статусов нет — всё в порядке. */
    static Level worst(List<Status> statuses) {
        return statuses.stream().map(Status::level).max(Enum::compareTo).orElse(Level.OK);
    }

    static long count(List<Status> statuses, Level level) {
        return statuses.stream().filter(s -> s.level() == level).count();
    }
}
