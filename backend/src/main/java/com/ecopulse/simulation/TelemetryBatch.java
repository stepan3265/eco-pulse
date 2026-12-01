package com.ecopulse.simulation;

import java.time.LocalDateTime;
import java.util.List;

/** Всё, что пришло с завода за один интервал. */
public record TelemetryBatch(
        LocalDateTime time,
        List<BoilerTelemetry> boilers,
        NetworkTelemetry network,
        NmuNotice nmuNotice
) {
}
