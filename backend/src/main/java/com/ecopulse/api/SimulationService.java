package com.ecopulse.api;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Крутит симуляции всех площадок сотрудника в реальном времени.
 * Модельные часы общие: пауза, скорость и «сначала» действуют на все площадки сразу.
 */
@Service
public class SimulationService {

    /** Через сколько после окончания сценария начинать заново, если включён повтор. */
    private static final long LOOP_PAUSE_MS = 60_000;

    private final Map<String, PlantRun> runs = new LinkedHashMap<>();
    private final boolean loop;
    private long finishedAt = 0;

    private boolean running = true;
    private int ticksPerSecond;
    private long lastTickAt = 0;

    public SimulationService(@Value("${ecopulse.simulation.ticks-per-second:1}") int ticksPerSecond,
                             @Value("${ecopulse.simulation.loop:false}") boolean loop) {
        this.ticksPerSecond = ticksPerSecond;
        this.loop = loop;
        for (Plant plant : Plant.ALL) {
            runs.put(plant.id(), new PlantRun(plant));
        }
    }

    @Scheduled(fixedRate = 50)
    public synchronized void onTimer() {
        long now = System.currentTimeMillis();
        if (isFinished()) {
            restartIfLooping(now);
            return;
        }
        finishedAt = 0;
        if (!running) {
            return;
        }
        if (now - lastTickAt >= 1000L / ticksPerSecond) {
            lastTickAt = now;
            step();
        }
    }

    /** На публичном демо сценарий крутится по кругу: минута на финальной картинке — и заново. */
    private void restartIfLooping(long now) {
        if (!loop) {
            return;
        }
        if (finishedAt == 0) {
            finishedAt = now;
        } else if (now - finishedAt >= LOOP_PAUSE_MS) {
            finishedAt = 0;
            running = true;
            reset();
        }
    }

    public synchronized void step() {
        runs.values().forEach(PlantRun::step);
    }

    public synchronized void reset() {
        runs.values().forEach(PlantRun::reset);
    }

    public synchronized void setRunning(boolean running) {
        this.running = running;
    }

    public synchronized void setTicksPerSecond(int value) {
        this.ticksPerSecond = Math.max(1, Math.min(20, value));
    }

    /** Дашборд одной площадки. Неизвестный или пустой код — первая площадка. */
    public synchronized DashboardDto snapshot(String plantId) {
        PlantRun run = runs.getOrDefault(plantId, runs.values().iterator().next());
        return run.snapshot(running, ticksPerSecond);
    }

    public synchronized List<PlantSummaryDto> plants() {
        return runs.values().stream().map(PlantRun::summary).toList();
    }

    private boolean isFinished() {
        return runs.values().stream().allMatch(PlantRun::isFinished);
    }
}
