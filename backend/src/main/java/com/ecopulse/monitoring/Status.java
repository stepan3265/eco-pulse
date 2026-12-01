package com.ecopulse.monitoring;

import java.time.LocalDateTime;

/**
 * Текущий статус по одному правилу и одному объекту.
 * Например: «Котёл №2 — режим НМУ — 🟢 снижение 22% из нужных 20%».
 *
 * @param key      уникальный ключ, например {@code nmu:2} или {@code limit:3:SO2}
 * @param subject  к чему относится: «Котёл №2», «Источник №3», «Тепловая сеть»
 * @param since    с какого момента держится этот уровень
 */
public record Status(
        String key,
        Category category,
        Level level,
        String subject,
        String message,
        LocalDateTime since
) {
}
