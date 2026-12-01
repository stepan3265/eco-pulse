package com.ecopulse.simulation;

import java.time.LocalDateTime;

/**
 * Показания тепловой сети на выходе станции.
 *
 * @param outdoorTempC        температура наружного воздуха
 * @param supplyTempC         температура в подающей линии (горячая вода уходит в город)
 * @param returnTempC         температура в обратной линии (вода вернулась из домов)
 * @param returnScheduleTempC сколько должно быть в обратной линии по температурному графику
 * @param indoorTempEstimateC расчётная оценка температуры в квартирах (напрямую не измеряется)
 */
public record NetworkTelemetry(
        LocalDateTime time,
        double outdoorTempC,
        double supplyTempC,
        double returnTempC,
        double returnScheduleTempC,
        double indoorTempEstimateC
) {
}
