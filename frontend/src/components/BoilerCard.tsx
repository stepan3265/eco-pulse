import type { Boiler, Pollutant } from '../types'
import { POLLUTANT_LABEL } from '../types'
import { BOILER_COLORS, num } from '../format'

interface Props {
  boiler: Boiler
  requiredPct: number | null
  nmuActive: boolean
}

const POLLUTANTS: Pollutant[] = ['SO2', 'NOX', 'DUST']

export function BoilerCard({ boiler, requiredPct, nmuActive }: Props) {
  const r = boiler.reductionPct
  const reductionClass =
    r === null || requiredPct === null || !nmuActive
      ? ''
      : r >= requiredPct - 0.5
        ? 'good'
        : r >= 0
          ? 'lag'
          : 'bad'

  return (
    <article className="card boiler" style={{ borderTopColor: BOILER_COLORS[boiler.id] }}>
      <header>
        <h3>{boiler.name}</h3>
        <span className="muted">{boiler.sourceName}</span>
      </header>

      <div className="load">
        <div>
          <span className="muted">Нагрузка</span>
          <strong>{num(boiler.actualLoadMw)} МВт</strong>
        </div>
        <div>
          <span className="muted">по графику</span>
          <span>{num(boiler.plannedLoadMw)} МВт</span>
        </div>
      </div>

      {r !== null && requiredPct !== null && (
        <div className={`reduction ${reductionClass}`}>
          <div className="reduction-label">
            <span>Снижение выбросов</span>
            <strong>
              {num(r)}% <span className="muted">/ {requiredPct}%</span>
            </strong>
          </div>
          <div className="bar">
            <div className="bar-fill" style={{ width: `${Math.max(0, Math.min(100, (r / 40) * 100))}%` }} />
            <div className="bar-target" style={{ left: `${(requiredPct / 40) * 100}%` }} title="Требуемое снижение" />
          </div>
        </div>
      )}

      <ul className="gauges">
        {POLLUTANTS.map((p) => {
          const value = boiler.concentrationMg[p]
          const limit = boiler.limitMg[p]
          const ratio = value / limit
          const cls = ratio > 1 ? 'bad' : ratio >= 0.9 ? 'lag' : 'good'
          return (
            <li key={p}>
              <div className="gauge-label">
                <span>{POLLUTANT_LABEL[p]}</span>
                <span>
                  {num(value)} <span className="muted">/ {num(limit)} мг/м³</span>
                </span>
              </div>
              <div className="bar">
                <div className={`bar-fill ${cls}`} style={{ width: `${Math.min(100, (ratio / 1.25) * 100)}%` }} />
                <div className="bar-target" style={{ left: `${100 / 1.25}%` }} title="Норматив" />
              </div>
            </li>
          )
        })}
      </ul>
    </article>
  )
}
