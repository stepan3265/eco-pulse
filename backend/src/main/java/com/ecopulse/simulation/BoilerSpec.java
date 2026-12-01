package com.ecopulse.simulation;

import java.util.Map;

/**
 * Паспорт котла и его дымовой трубы (источника выбросов).
 *
 * @param id                  номер котла; номер источника выбросов совпадает с ним
 * @param ratedMw             номинальная тепловая мощность, МВт
 * @param baseConcentrationMg концентрации в дымовых газах при обычном угле, мг/нм³
 *                            (для NOx — при номинальной нагрузке)
 * @param limitMg             нормативы из экологического разрешения, мг/нм³
 */
public record BoilerSpec(
        int id,
        double ratedMw,
        Map<Pollutant, Double> baseConcentrationMg,
        Map<Pollutant, Double> limitMg
) {

    public String name() {
        return "Котёл №" + id;
    }

    public String sourceName() {
        return "Источник №" + id;
    }
}
