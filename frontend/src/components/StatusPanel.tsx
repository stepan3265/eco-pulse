import type { Status } from '../types'
import { hhmm, levelIcon } from '../format'

export function StatusPanel({ statuses }: { statuses: Status[] }) {
  return (
    <section className="panel">
      <h2>Что происходит сейчас</h2>
      {statuses.length === 0 ? (
        <p className="muted">🟢 Все источники в норме, режим НМУ не объявлен.</p>
      ) : (
        <ul className="statuses">
          {statuses.map((s) => (
            <li key={s.key} className={`status level-${s.level.toLowerCase()}`}>
              <span className="status-icon">{levelIcon(s.level, s.category)}</span>
              <span className="status-text">
                <strong>{s.subject}:</strong> {s.message}
              </span>
              <span className="status-since" title="С какого момента держится этот статус">
                с {hhmm(s.since)}
              </span>
            </li>
          ))}
        </ul>
      )}
    </section>
  )
}
