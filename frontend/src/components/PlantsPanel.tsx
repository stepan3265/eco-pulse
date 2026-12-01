import type { PlantSummary } from '../types'
import { PlantMap } from './PlantMap'

interface Props {
  plants: PlantSummary[]
  selected: string
  onSelect: (id: string) => void
}

const NMU_TEXT = {
  NONE: 'НМУ не объявлен',
  ANNOUNCED: 'НМУ объявлен',
  ACTIVE: 'действует НМУ',
  ENDED: 'НМУ завершён',
} as const

/** «Мои площадки»: список слева, карта справа. Клик по любому из них переключает дашборд. */
export function PlantsPanel({ plants, selected, onSelect }: Props) {
  const critical = plants.filter((p) => p.level === 'CRITICAL').length
  return (
    <section className="panel plants-panel">
      <div className="plants-side">
        <h2>Мои площадки</h2>
        <div className="plants-kpi">
          <div>
            <strong>{plants.length}</strong>
            <span>площадки</span>
          </div>
          <div className={critical > 0 ? 'kpi-bad' : ''}>
            <strong>{critical}</strong>
            <span>с нарушениями</span>
          </div>
        </div>
        <ul className="plants-list">
          {plants.map((p) => (
            <li key={p.id}>
              <button
                className={`plant-item lvl-${p.level.toLowerCase()}${p.id === selected ? ' selected' : ''}`}
                onClick={() => onSelect(p.id)}
                aria-pressed={p.id === selected}
              >
                <span className="plant-dot" />
                <span className="plant-info">
                  <strong>{p.name}</strong>
                  <span className="muted">
                    {p.city} · {NMU_TEXT[p.nmuPhase]}
                  </span>
                </span>
                <span className="plant-counts">
                  {p.criticalCount > 0 && <span className="count bad">{p.criticalCount}</span>}
                  {p.warningCount > 0 && <span className="count lag">{p.warningCount}</span>}
                  {p.criticalCount + p.warningCount === 0 && <span className="count good">✓</span>}
                </span>
              </button>
            </li>
          ))}
        </ul>
      </div>
      <PlantMap plants={plants} selected={selected} onSelect={onSelect} />
    </section>
  )
}
