package com.ecopulse.monitoring;

import com.ecopulse.simulation.BoilerSpec;
import com.ecopulse.simulation.BoilerTelemetry;
import com.ecopulse.simulation.NetworkTelemetry;
import com.ecopulse.simulation.NmuNotice;
import com.ecopulse.simulation.Pollutant;
import com.ecopulse.simulation.TelemetryBatch;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Движок мониторинга. Получает показания с завода и по набору правил решает,
 * всё ли в порядке. Знает только паспорта котлов (нормативы) и показания —
 * ничего о том, как устроен симулятор. Подключи реальные датчики — правила останутся те же.
 *
 * <p>Правила:
 * <ol>
 *   <li><b>Режим НМУ.</b> Снижение выбросов за последний час против того, что было бы в обычном режиме.</li>
 *   <li><b>Нормативы.</b> Средняя за 20 минут концентрация против норматива из разрешения.</li>
 *   <li><b>Тепловая сеть.</b> Температура обратной линии против температурного графика.</li>
 *   <li><b>Датчики.</b> Значение, которое не меняется 15+ минут, — признак неисправности.</li>
 * </ol>
 */
public class MonitoringEngine {

    /** Окно усреднения для норматива — 20 минут, как в АСМ. */
    static final Duration NORMATIVE_WINDOW = Duration.ofMinutes(20);
    /** Окно оценки снижения в режиме НМУ. */
    static final Duration NMU_WINDOW = Duration.ofHours(1);
    /** Период до оповещения, по которому вычисляется «обычный» удельный выброс котла. */
    static final Duration BASELINE_WINDOW = Duration.ofHours(1);
    /** Доля норматива, после которой предупреждаем о приближении. */
    static final double NEAR_LIMIT_ENTER = 0.90;
    static final double NEAR_LIMIT_EXIT = 0.87;
    /** Сколько одинаковых показаний подряд считаем залипанием датчика. */
    static final int STUCK_READINGS = 4;
    /** Отклонение обратной линии от графика, °C. */
    static final double RETURN_WARN_DEVIATION = -2.0;
    static final double RETURN_WARN_EXIT_DEVIATION = -1.5;
    static final double RETURN_CRITICAL_DEVIATION = -7.0;

    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");
    private static final int HISTORY_LIMIT = 48; // 4 часа по 5 минут

    private final Map<Integer, BoilerSpec> specs = new LinkedHashMap<>();
    private final Map<Integer, Deque<BoilerTelemetry>> boilerHistory = new HashMap<>();
    private final Deque<NetworkTelemetry> networkHistory = new ArrayDeque<>();
    /** Удельный выброс котла в обычном режиме, г/с на 1 МВт. Фиксируется в момент оповещения о НМУ. */
    private final Map<Integer, Double> baselineGsPerMw = new HashMap<>();

    private final Map<String, Status> statuses = new LinkedHashMap<>();
    private final List<AlertEvent> events = new ArrayList<>();

    public MonitoringEngine(List<BoilerSpec> boilers) {
        for (BoilerSpec b : boilers) {
            specs.put(b.id(), b);
            boilerHistory.put(b.id(), new ArrayDeque<>());
        }
    }

    /** Обработать очередную порцию показаний. Возвращает новые события журнала. */
    public List<AlertEvent> ingest(TelemetryBatch batch) {
        for (BoilerTelemetry t : batch.boilers()) {
            push(boilerHistory.get(t.boilerId()), t);
        }
        push(networkHistory, batch.network());

        Map<String, Status> next = new LinkedHashMap<>();
        NmuNotice nmu = batch.nmuNotice();
        if (nmu != null) {
            captureBaseline(nmu);
            checkNmu(batch.time(), nmu, next);
        }
        for (BoilerSpec spec : specs.values()) {
            checkNormatives(batch.time(), spec, next);
            checkSensors(batch.time(), spec, next);
        }
        checkHeatNetwork(batch.time(), next);

        return applyStatuses(batch.time(), next);
    }

    public List<Status> statuses() {
        return statuses.values().stream()
                .sorted(Comparator.comparing(Status::level).reversed()
                        .thenComparing(Status::category)
                        .thenComparing(Status::key))
                .toList();
    }

    public List<AlertEvent> events() {
        return List.copyOf(events);
    }

    /** Снижение выбросов котла за последний час в режиме НМУ, %. Пусто, если режим не действует. */
    public Optional<Double> nmuReductionPct(int boilerId, LocalDateTime now, NmuNotice nmu) {
        Double baseline = baselineGsPerMw.get(boilerId);
        if (baseline == null || now.isBefore(nmu.announcedAt())) {
            return Optional.empty();
        }
        LocalDateTime from = evaluationStart(now, nmu);
        double actual = 0;
        double expected = 0;
        for (BoilerTelemetry t : boilerHistory.get(boilerId)) {
            if (!t.time().isBefore(from)) {
                actual += t.totalMassGs();
                expected += t.plannedLoadMw() * baseline;
            }
        }
        if (expected == 0) {
            return Optional.empty();
        }
        return Optional.of((1 - actual / expected) * 100);
    }

    // ---------------------------------------------------------------- правило 1: режим НМУ

    /**
     * Сколько котёл выбрасывал бы в обычном режиме, узнаём по последнему часу до оповещения:
     * удельный выброс (г/с на МВт) × плановая нагрузка по графику.
     */
    private void captureBaseline(NmuNotice nmu) {
        if (!baselineGsPerMw.isEmpty()) {
            return;
        }
        LocalDateTime from = nmu.announcedAt().minus(BASELINE_WINDOW);
        for (BoilerSpec spec : specs.values()) {
            double mass = 0;
            double load = 0;
            for (BoilerTelemetry t : boilerHistory.get(spec.id())) {
                if (!t.time().isBefore(from) && t.time().isBefore(nmu.announcedAt())) {
                    mass += t.totalMassGs();
                    load += t.actualLoadMw();
                }
            }
            if (load > 0) {
                baselineGsPerMw.put(spec.id(), mass / load);
            }
        }
    }

    private void checkNmu(LocalDateTime now, NmuNotice nmu, Map<String, Status> out) {
        if (!now.isBefore(nmu.to())) {
            return;
        }
        double required = nmu.requiredReductionPct();
        String period = HH_MM.format(nmu.from()) + "–" + HH_MM.format(nmu.to());

        if (now.isBefore(nmu.from())) {
            double plant = plantReductionPct(now, nmu);
            out.put("nmu:plant", status("nmu:plant", Category.NMU_COMPLIANCE, Level.INFO, "Станция",
                    String.format(Locale.ROOT,
                            "Объявлен НМУ %d степени на %s: снизить выбросы на %s%%. Сейчас снижение %s%%",
                            nmu.regime(), period, pct(required), pct(plant))));
            return;
        }

        for (BoilerSpec spec : specs.values()) {
            nmuReductionPct(spec.id(), now, nmu).ifPresent(r -> {
                String key = "nmu:" + spec.id();
                Level level;
                String msg;
                if (r >= required - 0.5) {
                    level = Level.OK;
                    msg = "снижение " + pct(r) + "% из нужных " + pct(required) + "%";
                } else if (r >= 0) {
                    level = Level.WARNING;
                    msg = "снижение " + pct(r) + "%, отстаёт от плана (нужно " + pct(required) + "%)";
                } else {
                    level = Level.CRITICAL;
                    msg = "выбросы выросли на " + pct(-r) + "% вместо снижения на " + pct(required) + "%";
                }
                out.put(key, status(key, Category.NMU_COMPLIANCE, level, spec.name(), msg));
            });
        }

        double plant = plantReductionPct(now, nmu);
        Level plantLevel = plant >= required - 0.5 ? Level.OK : plant >= 0 ? Level.WARNING : Level.CRITICAL;
        out.put("nmu:plant", status("nmu:plant", Category.NMU_COMPLIANCE, plantLevel, "Станция",
                String.format(Locale.ROOT, "НМУ %d степени до %s: снижение по станции %s%% из нужных %s%%",
                        nmu.regime(), HH_MM.format(nmu.to()), pct(plant), pct(required))));
    }

    /**
     * С какого момента считать снижение. Пока режим не начался — по последним 20 минутам
     * (видно, как персонал готовится). В режиме — с его начала, но не больше часа назад:
     * минуты подготовки до 18:00 на оценку не влияют.
     */
    private static LocalDateTime evaluationStart(LocalDateTime now, NmuNotice nmu) {
        if (now.isBefore(nmu.from())) {
            return now.minus(NORMATIVE_WINDOW).plusMinutes(1);
        }
        return latest(nmu.from(), now.minus(NMU_WINDOW).plusMinutes(1));
    }

    private double plantReductionPct(LocalDateTime now, NmuNotice nmu) {
        LocalDateTime from = evaluationStart(now, nmu);
        double actual = 0;
        double expected = 0;
        for (BoilerSpec spec : specs.values()) {
            Double baseline = baselineGsPerMw.get(spec.id());
            if (baseline == null) {
                continue;
            }
            for (BoilerTelemetry t : boilerHistory.get(spec.id())) {
                if (!t.time().isBefore(from)) {
                    actual += t.totalMassGs();
                    expected += t.plannedLoadMw() * baseline;
                }
            }
        }
        return expected == 0 ? 0 : (1 - actual / expected) * 100;
    }

    // ---------------------------------------------------------------- правило 2: нормативы

    private void checkNormatives(LocalDateTime now, BoilerSpec spec, Map<String, Status> out) {
        for (Pollutant p : Pollutant.values()) {
            String key = "limit:" + spec.id() + ":" + p.name();
            double avg = averageConcentration(spec.id(), p, now);
            double limit = spec.limitMg().get(p);
            double ratio = avg / limit;
            Status previous = statuses.get(key);
            boolean wasNear = previous != null && previous.level() != Level.OK;

            if (ratio > 1.0) {
                out.put(key, status(key, Category.NORMATIVE, Level.CRITICAL, spec.sourceName(),
                        String.format(Locale.ROOT, "%s выше норматива: %s мг/м³ при нормативе %s (+%s%%)",
                                p.label(), num(avg), num(limit), pct((ratio - 1) * 100))));
            } else if (ratio >= NEAR_LIMIT_ENTER || (wasNear && ratio >= NEAR_LIMIT_EXIT)) {
                out.put(key, status(key, Category.NORMATIVE, Level.WARNING, spec.sourceName(),
                        String.format(Locale.ROOT, "%s близко к нормативу: %s мг/м³ — %s%% от норматива %s",
                                p.label(), num(avg), pct(ratio * 100), num(limit))));
            }
        }
    }

    private double averageConcentration(int boilerId, Pollutant p, LocalDateTime now) {
        LocalDateTime from = now.minus(NORMATIVE_WINDOW);
        double sum = 0;
        int n = 0;
        for (BoilerTelemetry t : boilerHistory.get(boilerId)) {
            if (t.time().isAfter(from)) {
                sum += t.concentrationMg().get(p);
                n++;
            }
        }
        return n == 0 ? 0 : sum / n;
    }

    // ---------------------------------------------------------------- правило 3: датчики

    private void checkSensors(LocalDateTime now, BoilerSpec spec, Map<String, Status> out) {
        List<BoilerTelemetry> history = new ArrayList<>(boilerHistory.get(spec.id()));
        if (history.size() < STUCK_READINGS) {
            return;
        }
        for (Pollutant p : Pollutant.values()) {
            double last = history.get(history.size() - 1).concentrationMg().get(p);
            int same = 0;
            for (int i = history.size() - 1; i >= 0; i--) {
                if (history.get(i).concentrationMg().get(p) == last) {
                    same++;
                } else {
                    break;
                }
            }
            String key = "sensor:" + spec.id() + ":" + p.name();
            if (last <= 0) {
                out.put(key, status(key, Category.SENSOR, Level.WARNING, spec.sourceName(),
                        "датчик " + p.label() + " показывает 0 — нет данных"));
            } else if (same >= STUCK_READINGS) {
                long minutes = Duration.between(history.get(history.size() - same).time(), now).toMinutes();
                out.put(key, status(key, Category.SENSOR, Level.WARNING, spec.sourceName(),
                        String.format(Locale.ROOT,
                                "датчик %s передаёт одно и то же значение (%s мг/м³) уже %d мин — возможна неисправность",
                                p.label(), num(last), minutes)));
            }
        }
    }

    // ---------------------------------------------------------------- правило 4: тепловая сеть

    private void checkHeatNetwork(LocalDateTime now, Map<String, Status> out) {
        if (networkHistory.size() < 6) {
            return;
        }
        List<NetworkTelemetry> h = new ArrayList<>(networkHistory);
        NetworkTelemetry last = h.get(h.size() - 1);
        double deviation = last.returnTempC() - last.returnScheduleTempC();
        double recent = avgReturnDeviation(h, h.size() - 3, h.size());
        double before = avgReturnDeviation(h, h.size() - 6, h.size() - 3);
        boolean falling = recent < before - 0.1;

        Status previous = statuses.get("heat:return");
        boolean wasWarning = previous != null && previous.level() != Level.OK;
        boolean wasCritical = previous != null && previous.level() == Level.CRITICAL;

        String key = "heat:return";
        String temps = String.format(Locale.ROOT, "%s °C при графике %s °C, в квартирах ≈ %s °C",
                num1(last.returnTempC()), num1(last.returnScheduleTempC()), num1(last.indoorTempEstimateC()));

        // Гистерезис: из «красного» выходим, только когда стало заметно лучше, а не от шума датчика.
        if (deviation <= RETURN_CRITICAL_DEVIATION
                || (wasCritical && deviation <= RETURN_CRITICAL_DEVIATION + 1.0)) {
            out.put(key, status(key, Category.HEAT_NETWORK, Level.CRITICAL, "Тепловая сеть",
                    "Обратная линия сильно ниже графика — квартиры остывают: " + temps));
        } else if ((deviation <= RETURN_WARN_DEVIATION && falling)
                || (wasWarning && deviation <= RETURN_WARN_EXIT_DEVIATION)) {
            out.put(key, status(key, Category.HEAT_NETWORK, Level.WARNING, "Тепловая сеть",
                    "Температура в обратной линии падает, квартиры начинают остывать: " + temps));
        }
    }

    private static double avgReturnDeviation(List<NetworkTelemetry> h, int from, int to) {
        double sum = 0;
        for (int i = from; i < to; i++) {
            sum += h.get(i).returnTempC() - h.get(i).returnScheduleTempC();
        }
        return sum / (to - from);
    }

    // ---------------------------------------------------------------- журнал

    /**
     * Сравнивает новые статусы с прежними. Событие в журнал пишется, только если
     * статус появился, сменил уровень или пропал («вернулось в норму»).
     */
    private List<AlertEvent> applyStatuses(LocalDateTime now, Map<String, Status> next) {
        List<AlertEvent> created = new ArrayList<>();
        for (Status s : next.values()) {
            Status old = statuses.get(s.key());
            if (old == null || old.level() != s.level()) {
                created.add(new AlertEvent(now, s.key(), s.category(), s.level(), s.subject(), s.message()));
                statuses.put(s.key(), s);
            } else {
                statuses.put(s.key(), new Status(s.key(), s.category(), s.level(), s.subject(), s.message(), old.since()));
            }
        }
        for (Status old : List.copyOf(statuses.values())) {
            if (!next.containsKey(old.key())) {
                statuses.remove(old.key());
                if (old.level() != Level.OK && old.level() != Level.INFO) {
                    created.add(new AlertEvent(now, old.key(), old.category(), Level.OK, old.subject(),
                            resolvedMessage(old)));
                }
            }
        }
        events.addAll(created);
        return created;
    }

    private static String resolvedMessage(Status old) {
        return switch (old.category()) {
            case NMU_COMPLIANCE -> "режим НМУ завершён";
            case NORMATIVE -> "концентрация вернулась в норму";
            case HEAT_NETWORK -> "температура в обратной линии вернулась к графику";
            case SENSOR -> "датчик снова передаёт меняющиеся значения";
        };
    }

    // ---------------------------------------------------------------- утилиты

    private Status status(String key, Category category, Level level, String subject, String message) {
        return new Status(key, category, level, subject, message, currentTime());
    }

    private LocalDateTime currentTime() {
        return networkHistory.isEmpty() ? null : networkHistory.peekLast().time();
    }

    private static <T> void push(Deque<T> deque, T value) {
        deque.addLast(value);
        while (deque.size() > HISTORY_LIMIT) {
            deque.removeFirst();
        }
    }

    private static LocalDateTime latest(LocalDateTime a, LocalDateTime b) {
        return a.isAfter(b) ? a : b;
    }

    private static String pct(double v) {
        return String.valueOf(Math.round(v));
    }

    private static String num(double v) {
        return String.format(Locale.ROOT, "%,d", Math.round(v)).replace(',', '\u00A0');
    }

    private static String num1(double v) {
        return String.format(Locale.ROOT, "%.1f", v).replace('.', ',');
    }
}
