package com.ecopulse;

import com.ecopulse.monitoring.AlertEvent;
import com.ecopulse.monitoring.Category;
import com.ecopulse.monitoring.Level;
import com.ecopulse.monitoring.MonitoringEngine;
import com.ecopulse.simulation.PlantSimulator;
import com.ecopulse.simulation.Scenario;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Прогоняет весь вечер с НМУ и проверяет, что мониторинг замечает каждую из подстроенных проблем. */
class ScenarioMonitoringTest {

    private List<AlertEvent> runScenario() {
        PlantSimulator simulator = new PlantSimulator(42);
        MonitoringEngine engine = new MonitoringEngine(Scenario.BOILERS);
        List<AlertEvent> all = new ArrayList<>();
        while (!simulator.isFinished()) {
            all.addAll(engine.ingest(simulator.tick()));
        }
        all.forEach(e -> System.out.printf("%s  %-8s %-14s %s%n",
                e.time().toLocalTime(), e.level(), e.subject(), e.message()));
        return all;
    }

    @Test
    void detectsEveryProblemOfTheEvening() {
        List<AlertEvent> events = runScenario();

        // 🟢 Котёл №2 выполняет режим НМУ
        assertThat(events).anySatisfy(e -> {
            assertThat(e.key()).isEqualTo("nmu:2");
            assertThat(e.level()).isEqualTo(Level.OK);
            assertThat(e.message()).contains("из нужных 20%");
        });

        // 🟡 Котёл №4 отстаёт от плана
        assertThat(events).anySatisfy(e -> {
            assertThat(e.key()).isEqualTo("nmu:4");
            assertThat(e.level()).isEqualTo(Level.WARNING);
            assertThat(e.message()).contains("отстаёт от плана");
        });

        // 🔴 Источник №3: SO₂ выше норматива
        assertThat(events).anySatisfy(e -> {
            assertThat(e.key()).isEqualTo("limit:3:SO2");
            assertThat(e.level()).isEqualTo(Level.CRITICAL);
            assertThat(e.subject()).isEqualTo("Источник №3");
        });

        // ⚠️ Квартиры начинают остывать
        assertThat(events).anySatisfy(e -> {
            assertThat(e.category()).isEqualTo(Category.HEAT_NETWORK);
            assertThat(e.level()).isEqualTo(Level.WARNING);
            assertThat(e.message()).contains("квартиры начинают остывать");
        });

        // Залипший датчик пыли на трубе №2
        assertThat(events).anySatisfy(e -> {
            assertThat(e.key()).isEqualTo("sensor:2:DUST");
            assertThat(e.level()).isEqualTo(Level.WARNING);
        });
    }

    @Test
    void quietBeforeNmuExceptKnownDustOnBoiler4() {
        PlantSimulator simulator = new PlantSimulator(7);
        MonitoringEngine engine = new MonitoringEngine(Scenario.BOILERS);
        // До оповещения о НМУ (17:00) на станции всё штатно; у котла №4 старый фильтр — пыль близко к нормативу.
        while (simulator.time().isBefore(Scenario.NMU.announcedAt())) {
            engine.ingest(simulator.tick());
        }
        assertThat(engine.statuses()).allSatisfy(s -> {
            assertThat(s.level()).isNotEqualTo(Level.CRITICAL);
            if (s.level() == Level.WARNING) {
                assertThat(s.key()).isEqualTo("limit:4:DUST");
            }
        });
    }
}
