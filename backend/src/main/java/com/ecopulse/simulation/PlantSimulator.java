package com.ecopulse.simulation;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Симулятор ТЭЦ: котлы, дымовые трубы с датчиками АСМ и тепловая сеть города.
 *
 * <p>Физика упрощённая, но с правильными зависимостями:
 * <ul>
 *   <li>Сколько тепла нужно городу — линейно от разницы температур внутри и снаружи.</li>
 *   <li>Расход дымовых газов пропорционален сожжённому топливу.</li>
 *   <li>Концентрация SO₂ зависит от серы в угле, а не от нагрузки:
 *       снижение нагрузки уменьшает массу выброса, но не концентрацию.</li>
 *   <li>NOx растёт с нагрузкой (горячее пламя — больше оксидов азота).</li>
 *   <li>Дома остывают медленно (тепловая инерция), поэтому недотоп виден не сразу.</li>
 * </ul>
 *
 * <p>Класс не знает ничего о мониторинге: он только выдаёт «показания приборов».
 */
public class PlantSimulator {

    /** Отопительная нагрузка города при расчётной температуре −31 °C, МВт. */
    private static final double PEAK_HEATING_MW = 2600;
    private static final double DESIGN_OUTDOOR_C = -31;
    private static final double INDOOR_TARGET_C = 20;
    /** Теплопотери зданий на 1 °C разницы температур, МВт/°C. */
    private static final double LOSS_MW_PER_DEG = PEAK_HEATING_MW / (INDOOR_TARGET_C - DESIGN_OUTDOOR_C);
    /** Тепловая ёмкость застройки, МВт·ч на 1 °C: чем больше, тем медленнее остывают квартиры. */
    private static final double BUILDINGS_CAPACITY_MWH_PER_DEG = 1400;
    private static final double BOILER_EFFICIENCY = 0.85;
    /** Объём дымовых газов на 1 МВт мощности топлива, нм³/ч. */
    private static final double FLUE_GAS_NM3H_PER_FUEL_MW = 1300;
    private static final double SENSOR_NOISE = 0.02;

    private final Random random;
    private LocalDateTime time;
    private double indoorTempC;
    private final Map<Integer, Double> nmuLoadCut = new HashMap<>();
    private final Map<Integer, Map<Pollutant, Double>> lastReported = new HashMap<>();

    public PlantSimulator(long seed) {
        this.random = new Random(seed);
        this.time = Scenario.START;
        this.indoorTempC = INDOOR_TARGET_C;
        for (BoilerSpec b : Scenario.BOILERS) {
            nmuLoadCut.put(b.id(), 0.0);
        }
    }

    public LocalDateTime time() {
        return time;
    }

    public boolean isFinished() {
        return !time.isBefore(Scenario.END);
    }

    /** Выдаёт показания за текущий интервал и сдвигает модельное время на 5 минут. */
    public TelemetryBatch tick() {
        double dtHours = Scenario.TICK_MINUTES / 60.0;
        double outdoor = Scenario.outdoorTemp(time);
        double hotWater = Scenario.hotWaterMw(time);

        // 1. Диспетчерский график: сколько тепла нужно городу в обычном режиме.
        double plannedTotal = LOSS_MW_PER_DEG * (INDOOR_TARGET_C - outdoor) + hotWater;
        double ratedTotal = Scenario.BOILERS.stream().mapToDouble(BoilerSpec::ratedMw).sum();

        // 2. Каждый котёл: плановая и фактическая нагрузка, дымовые газы, датчики.
        List<BoilerTelemetry> boilers = new ArrayList<>();
        double deliveredTotal = 0;
        for (BoilerSpec spec : Scenario.BOILERS) {
            double planned = plannedTotal * spec.ratedMw() / ratedTotal;
            double cut = updateLoadCut(spec.id());
            double actual = planned * (1 - cut);
            deliveredTotal += actual;

            double flow = actual / BOILER_EFFICIENCY * FLUE_GAS_NM3H_PER_FUEL_MW;
            Map<Pollutant, Double> conc = readSensors(spec, actual / spec.ratedMw());
            boilers.add(new BoilerTelemetry(time, spec.id(), planned, actual, noisy(flow), conc));
        }

        // 3. Тепловая сеть и дома.
        double heatingDelivered = deliveredTotal - hotWater;
        double losses = LOSS_MW_PER_DEG * (indoorTempC - outdoor);
        indoorTempC += (heatingDelivered - losses) * dtHours / BUILDINGS_CAPACITY_MWH_PER_DEG;

        double load = Math.pow((INDOOR_TARGET_C - outdoor) / (INDOOR_TARGET_C - DESIGN_OUTDOOR_C), 0.8);
        double supplySchedule = 20 + 110 * load;  // график 130/70 °C
        double returnSchedule = 20 + 50 * load;
        double deficit = Math.max(0, 1 - deliveredTotal / plannedTotal);
        double supply = supplySchedule - 60 * deficit + gauss(0.2);
        double ret = returnSchedule - 6 * (INDOOR_TARGET_C - indoorTempC) + gauss(0.2);

        NetworkTelemetry network = new NetworkTelemetry(time, outdoor, supply, ret, returnSchedule, indoorTempC);
        NmuNotice notice = time.isBefore(Scenario.NMU.announcedAt()) ? null : Scenario.NMU;

        TelemetryBatch batch = new TelemetryBatch(time, boilers, network, notice);
        time = time.plusMinutes(Scenario.TICK_MINUTES);
        return batch;
    }

    /**
     * Персонал выводит котёл на режим НМУ не мгновенно, а плавно:
     * доля снижения экспоненциально приближается к целевой.
     */
    private double updateLoadCut(int boilerId) {
        NmuNotice nmu = Scenario.NMU;
        boolean mustReduce = !time.isBefore(nmu.announcedAt()) && time.isBefore(nmu.to());
        double target = mustReduce ? Scenario.NMU_LOAD_REDUCTION.get(boilerId) : 0.0;
        double tau = Scenario.REACTION_MINUTES.get(boilerId);
        double current = nmuLoadCut.get(boilerId);
        double next = current + (target - current) * (1 - Math.exp(-Scenario.TICK_MINUTES / tau));
        nmuLoadCut.put(boilerId, next);
        return next;
    }

    private Map<Pollutant, Double> readSensors(BoilerSpec spec, double loadFraction) {
        Map<Pollutant, Double> values = new EnumMap<>(Pollutant.class);
        values.put(Pollutant.SO2, noisy(spec.baseConcentrationMg().get(Pollutant.SO2) * sulfurFactor(spec.id())));
        values.put(Pollutant.NOX, noisy(spec.baseConcentrationMg().get(Pollutant.NOX) * (0.55 + 0.45 * loadFraction)));
        values.put(Pollutant.DUST, noisy(spec.baseConcentrationMg().get(Pollutant.DUST)));

        // Неисправный датчик продолжает слать последнее значение.
        Map<Pollutant, Double> previous = lastReported.get(spec.id());
        if (previous != null
                && spec.id() == Scenario.STUCK_SENSOR_BOILER
                && !time.isBefore(Scenario.STUCK_SENSOR_FROM)) {
            values.put(Scenario.STUCK_SENSOR_POLLUTANT, previous.get(Scenario.STUCK_SENSOR_POLLUTANT));
        }
        lastReported.put(spec.id(), values);
        return Map.copyOf(values);
    }

    /** Высокосернистый уголь подмешивается постепенно за 30 минут. */
    private double sulfurFactor(int boilerId) {
        if (boilerId != Scenario.HIGH_SULFUR_BOILER || time.isBefore(Scenario.HIGH_SULFUR_FROM)) {
            return 1.0;
        }
        double minutes = java.time.Duration.between(Scenario.HIGH_SULFUR_FROM, time).toMinutes();
        double share = Math.min(1.0, minutes / 30.0);
        return 1.0 + (Scenario.HIGH_SULFUR_FACTOR - 1.0) * share;
    }

    private double noisy(double value) {
        return value * (1 + gauss(SENSOR_NOISE));
    }

    private double gauss(double sigma) {
        return random.nextGaussian() * sigma;
    }
}
