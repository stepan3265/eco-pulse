package com.ecopulse.simulation;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

/**
 * Сценарий демо: зимний вечер в Астане, Казгидромет объявляет НМУ.
 *
 * <ul>
 *   <li>14:00 — старт, всё работает в обычном режиме.</li>
 *   <li>17:00 — приходит оповещение: НМУ 1-й степени с 18:00 до 24:00, снизить выбросы на 20%.</li>
 *   <li>Котёл №1 и №2 снижают нагрузку как положено (на 25% и 22%).</li>
 *   <li>Котёл №3 не снижает, а в 19:00 на него приходит партия угля с повышенной серой.</li>
 *   <li>Котёл №4 снижает медленно и недостаточно — только на 12%.</li>
 *   <li>Из-за общего недотопа в городе начинает падать температура в обратной линии.</li>
 *   <li>21:30 — датчик пыли на трубе №2 «залипает» и передаёт одно и то же значение.</li>
 * </ul>
 */
public final class Scenario {

    public static final LocalDate DAY = LocalDate.of(2026, 12, 15);
    public static final LocalDateTime START = DAY.atTime(14, 0);
    public static final LocalDateTime END = DAY.plusDays(1).atTime(2, 0);
    public static final int TICK_MINUTES = 5;

    public static final NmuNotice NMU = new NmuNotice(
            DAY.atTime(17, 0),
            DAY.atTime(18, 0),
            DAY.plusDays(1).atStartOfDay(),
            1,
            20.0
    );

    /** Насколько каждый котёл реально снизит нагрузку в режиме НМУ (доля от плановой). */
    public static final Map<Integer, Double> NMU_LOAD_REDUCTION = Map.of(
            1, 0.25,
            2, 0.22,
            3, 0.0,
            4, 0.12
    );

    /** За сколько минут персонал котла выходит на новый режим (постоянная времени). */
    public static final Map<Integer, Double> REACTION_MINUTES = Map.of(
            1, 25.0,
            2, 30.0,
            3, 30.0,
            4, 70.0
    );

    /** Котёл №3 переходит на высокосернистый уголь. */
    public static final int HIGH_SULFUR_BOILER = 3;
    public static final LocalDateTime HIGH_SULFUR_FROM = DAY.atTime(19, 0);
    public static final double HIGH_SULFUR_FACTOR = 1.3;

    /** У котла №2 «залипает» датчик пыли. */
    public static final int STUCK_SENSOR_BOILER = 2;
    public static final Pollutant STUCK_SENSOR_POLLUTANT = Pollutant.DUST;
    public static final LocalDateTime STUCK_SENSOR_FROM = DAY.atTime(21, 30);

    public static final List<BoilerSpec> BOILERS = List.of(
            boiler(1, 800, 1300, 150),
            boiler(2, 800, 1300, 180),
            boiler(3, 600, 1300, 210),
            boiler(4, 600, 1300, 235)
    );

    private static BoilerSpec boiler(int id, double ratedMw, double so2, double dust) {
        return new BoilerSpec(
                id,
                ratedMw,
                Map.of(Pollutant.SO2, so2, Pollutant.NOX, 600.0, Pollutant.DUST, dust),
                Map.of(Pollutant.SO2, 1500.0, Pollutant.NOX, 650.0, Pollutant.DUST, 250.0)
        );
    }

    /** Температура на улице: днём −14 °C, к ночи опускается до −23 °C. */
    public static double outdoorTemp(LocalDateTime time) {
        double hours = minutesSinceStart(time) / 60.0;
        if (hours <= 8) {
            return -14 - hours; // 14:00 → 22:00: с −14 до −22
        }
        return -22 - (hours - 8) / 4.0; // к 02:00 около −23
    }

    /** Нагрузка горячего водоснабжения: вечером люди приходят домой — пик. */
    public static double hotWaterMw(LocalDateTime time) {
        LocalTime t = time.toLocalTime();
        if (!t.isBefore(LocalTime.of(18, 0)) && t.isBefore(LocalTime.of(22, 0))) {
            return 300;
        }
        return 150;
    }

    public static long minutesSinceStart(LocalDateTime time) {
        return java.time.Duration.between(START, time).toMinutes();
    }

    private Scenario() {
    }
}
