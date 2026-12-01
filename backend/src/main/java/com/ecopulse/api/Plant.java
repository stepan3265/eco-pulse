package com.ecopulse.api;

import java.util.List;

/**
 * Площадка (завод), которую ведёт сотрудник.
 *
 * @param id   короткий код для URL: {@code /api/dashboard?plant=pavlodar}
 * @param lat  широта, для точки на карте
 * @param lon  долгота
 * @param seed зерно генератора шума: у каждой площадки свои показания
 */
public record Plant(String id, String name, String city, double lat, double lon, long seed) {

    /** Площадки сотрудника. Первая открывается по умолчанию. */
    public static final List<Plant> ALL = List.of(
            new Plant("pavlodar", "ТЭЦ «Павлодар»", "Павлодар", 52.287, 76.967, 42),
            new Plant("uralsk", "ТЭЦ «Уральск»", "Уральск", 51.233, 51.367, 7)
    );
}
