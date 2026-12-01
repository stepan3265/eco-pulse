import type { AlertEvent } from '../types'
import { hhmm, levelIcon } from '../format'

export function EventLog({ events }: { events: AlertEvent[] }) {
  return (
    <section className="panel log">
      <h2>Журнал оповещений</h2>
      <p className="muted small">Новая запись — только когда статус появился, изменился или ушёл</p>
      {events.length === 0 ? (
        <p className="muted">Пока событий нет.</p>
      ) : (
        <ol className="events">
          {events.map((e, i) => (
            <li key={`${e.time}-${e.key}-${i}`} className={`event level-${e.level.toLowerCase()}`}>
              <time>{hhmm(e.time)}</time>
              <span className="status-icon">{levelIcon(e.level, e.category)}</span>
              <span>
                <strong>{e.subject}:</strong> {e.message}
              </span>
            </li>
          ))}
        </ol>
      )}
    </section>
  )
}
