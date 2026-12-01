package com.ecopulse.api;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class DashboardController {

    private final SimulationService simulation;

    public DashboardController(SimulationService simulation) {
        this.simulation = simulation;
    }

    /** Текущее состояние: показания, статусы, журнал, история для графиков. */
    @GetMapping("/dashboard")
    public DashboardDto dashboard() {
        return simulation.snapshot();
    }

    @PostMapping("/simulation/pause")
    public DashboardDto pause() {
        simulation.setRunning(false);
        return simulation.snapshot();
    }

    @PostMapping("/simulation/resume")
    public DashboardDto resume() {
        simulation.setRunning(true);
        return simulation.snapshot();
    }

    /** Один шаг (5 модельных минут) — удобно, когда симуляция на паузе. */
    @PostMapping("/simulation/step")
    public DashboardDto step() {
        simulation.step();
        return simulation.snapshot();
    }

    @PostMapping("/simulation/reset")
    public DashboardDto reset() {
        simulation.reset();
        return simulation.snapshot();
    }

    /** Скорость: сколько шагов по 5 минут в секунду (1–20). */
    @PostMapping("/simulation/speed")
    public DashboardDto speed(@RequestParam int ticksPerSecond) {
        simulation.setTicksPerSecond(ticksPerSecond);
        return simulation.snapshot();
    }
}
