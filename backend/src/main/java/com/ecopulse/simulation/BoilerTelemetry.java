package com.ecopulse.simulation;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * Показания по одному котлу за один интервал (5 минут модельного времени).
 * Это ровно то, что реально приходит с завода: нагрузка из АСУ ТП и датчики АСМ на трубе.
 *
 * @param plannedLoadMw  нагрузка по диспетчерскому графику в обычном режиме (без НМУ), МВт тепла
 * @param actualLoadMw   фактическая нагрузка котла, МВт тепла
 * @param flueGasFlowNm3h расход дымовых газов в трубе, нм³/ч
 * @param concentrationMg концентрации веществ в дымовых газах, мг/нм³
 */
public record BoilerTelemetry(
        LocalDateTime time,
        int boilerId,
        double plannedLoadMw,
        double actualLoadMw,
        double flueGasFlowNm3h,
        Map<Pollutant, Double> concentrationMg
) {

    /** Массовый выброс вещества, г/с = мг/нм³ × нм³/ч / 1000 / 3600. */
    public double massGs(Pollutant pollutant) {
        return concentrationMg.get(pollutant) * flueGasFlowNm3h / 1000.0 / 3600.0;
    }

    /** Суммарный массовый выброс всех измеряемых веществ, г/с. */
    public double totalMassGs() {
        double total = 0;
        for (Pollutant p : Pollutant.values()) {
            total += massGs(p);
        }
        return total;
    }
}
