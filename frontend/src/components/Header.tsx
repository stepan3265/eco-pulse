import type { Dashboard, PlantSummary } from '../types'
import type { ControlAction } from '../api'
import { hhmm, num } from '../format'
import { Logo } from './Logo'

interface Props {
  data: Dashboard
  plants: PlantSummary[]
  selected: string
  onSelect: (id: string) => void
  onControl: (action: ControlAction, speed?: number) => void
}

const SPEEDS = [1, 3, 10]

export function Header({ data, plants, selected, onSelect, onControl }: Props) {
  const { network } = data
  const date = new Date(data.time)
  const dateLabel = date.toLocaleDateString('ru-RU', { day: 'numeric', month: 'long' })

  return (
    <header className="header">
      <div className="brand">
        <span className="logo">
          <Logo size={34} />
        </span>
        <div>
          <div className="title">Eco Pulse</div>
          <div className="subtitle">Автопилот НМУ · демо на симуляторе</div>
        </div>
      </div>

      <nav className="plant-tabs" aria-label="Площадка">
        {plants.map((p) => (
          <button
            key={p.id}
            className={`plant-tab lvl-${p.level.toLowerCase()}${p.id === selected ? ' selected' : ''}`}
            onClick={() => onSelect(p.id)}
            aria-pressed={p.id === selected}
          >
            <span className="plant-dot" />
            {p.city}
          </button>
        ))}
      </nav>

      <div className="clock">
        <div className="clock-time">{hhmm(data.time)}</div>
        <div className="clock-meta">
          {dateLabel} · на улице {num(network.outdoorTempC, 1)} °C
        </div>
      </div>

      <NmuBanner data={data} />

      <div className="controls">
        {data.finished ? (
          <span className="finished">Сценарий завершён</span>
        ) : data.running ? (
          <button onClick={() => onControl('pause')}>⏸ Пауза</button>
        ) : (
          <>
            <button onClick={() => onControl('resume')}>▶ Пуск</button>
            <button onClick={() => onControl('step')}>+5 мин</button>
          </>
        )}
        <div className="speed" role="group" aria-label="Скорость">
          {SPEEDS.map((s) => (
            <button
              key={s}
              className={data.ticksPerSecond === s ? 'active' : ''}
              onClick={() => onControl('speed', s)}
              title={`${s * 5} модельных минут в секунду`}
            >
              ×{s}
            </button>
          ))}
        </div>
        <button onClick={() => onControl('reset')}>↺ Сначала</button>
      </div>

    </header>
  )
}

function NmuBanner({ data }: { data: Dashboard }) {
  const { nmu } = data
  const period = `${hhmm(nmu.from)}–${hhmm(nmu.to)}`
  switch (nmu.phase) {
    case 'NONE':
      return <div className="nmu nmu-none">Обычный режим · НМУ не объявлен</div>
    case 'ANNOUNCED':
      return (
        <div className="nmu nmu-announced">
          Объявлен НМУ {nmu.regime} степени на {period}
          {' '}
          <br />
          снизить выбросы на {nmu.requiredReductionPct}%
        </div>
      )
    case 'ACTIVE':
      return (
        <div className="nmu nmu-active">
          Действует НМУ {nmu.regime} степени до {hhmm(nmu.to)}
          {' '}
          <br />
          требуется снижение {nmu.requiredReductionPct}%
        </div>
      )
    case 'ENDED':
      return <div className="nmu nmu-none">Режим НМУ завершён в {hhmm(nmu.to)}</div>
  }
}
