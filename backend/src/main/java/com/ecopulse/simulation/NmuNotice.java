package com.ecopulse.simulation;

import java.time.LocalDateTime;

/**
 * Оповещение Казгидромета о неблагоприятных метеоусловиях (НМУ).
 *
 * @param announcedAt          когда пришло оповещение
 * @param from                 начало действия режима
 * @param to                   окончание действия режима
 * @param regime               степень режима (1, 2 или 3)
 * @param requiredReductionPct на сколько процентов предприятие обязано снизить выбросы
 */
public record NmuNotice(
        LocalDateTime announcedAt,
        LocalDateTime from,
        LocalDateTime to,
        int regime,
        double requiredReductionPct
) {

    public boolean isActiveAt(LocalDateTime time) {
        return !time.isBefore(from) && time.isBefore(to);
    }
}
