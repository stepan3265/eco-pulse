package com.ecopulse.api;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
public class DashboardController {

    private final SimulationService simulation;

    public DashboardController(SimulationService simulation) {
        this.simulation = simulation;
    }

    /** Площадки сотрудника для карты: координаты и сводка статусов. */
    @GetMapping("/plants")
    public List<PlantSummaryDto> plants() {
        return simulation.plants();
    }

    /** Текущее состояние площадки: показания, статусы, журнал, история для графиков. */
    @GetMapping("/dashboard")
    public DashboardDto dashboard(@RequestParam(required = false) String plant) {
        return simulation.snapshot(plant);
    }

    @PostMapping("/simulation/pause")
    public DashboardDto pause(@RequestParam(required = false) String plant) {
        simulation.setRunning(false);
        return simulation.snapshot(plant);
    }

    @PostMapping("/simulation/resume")
    public DashboardDto resume(@RequestParam(required = false) String plant) {
        simulation.setRunning(true);
        return simulation.snapshot(plant);
    }

    /** Один шаг (5 модельных минут) — удобно, когда симуляция на паузе. */
    @PostMapping("/simulation/step")
    public DashboardDto step(@RequestParam(required = false) String plant) {
        simulation.step();
        return simulation.snapshot(plant);
    }

    @PostMapping("/simulation/reset")
    public DashboardDto reset(@RequestParam(required = false) String plant) {
        simulation.reset();
        return simulation.snapshot(plant);
    }

    /** Скорость: сколько шагов по 5 минут в секунду (1–20). */
    @PostMapping("/simulation/speed")
    public DashboardDto speed(@RequestParam int ticksPerSecond, @RequestParam(required = false) String plant) {
        simulation.setTicksPerSecond(ticksPerSecond);
        return simulation.snapshot(plant);
    }
}
