package com.ecopulse.monitoring;

import java.time.LocalDateTime;

/**
 * Запись в журнале оповещений: статус появился, изменил уровень или ушёл.
 * Пока уровень не меняется, новые события не создаются — так оператора не заваливает дублями.
 */
public record AlertEvent(
        LocalDateTime time,
        String key,
        Category category,
        Level level,
        String subject,
        String message
) {
}
