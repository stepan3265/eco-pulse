import { useMemo } from 'react'
import { geoConicConformal, geoPath } from 'd3-geo'
import type { Feature, FeatureCollection, MultiPolygon } from 'geojson'
import type { Level, PlantSummary } from '../types'
import region from '../map/region.geo.json'

const W = 900
const H = 500

/** Города для ориентира. Площадки сотрудника рисуются отдельно, поверх. */
const CITIES: { name: string; lon: number; lat: number; capital?: boolean }[] = [
  { name: 'Астана', lon: 71.43, lat: 51.13, capital: true },
  { name: 'Алматы', lon: 76.95, lat: 43.24 },
  { name: 'Шымкент', lon: 69.6, lat: 42.32 },
  { name: 'Караганда', lon: 73.1, lat: 49.8 },
  { name: 'Актобе', lon: 57.21, lat: 50.28 },
  { name: 'Атырау', lon: 51.88, lat: 47.11 },
  { name: 'Актау', lon: 51.2, lat: 43.65 },
  { name: 'Костанай', lon: 63.62, lat: 53.21 },
  { name: 'Петропавловск', lon: 69.15, lat: 54.87 },
  { name: 'Кызылорда', lon: 65.5, lat: 44.85 },
  { name: 'Семей', lon: 80.23, lat: 50.41 },
  { name: 'Усть-Каменогорск', lon: 82.61, lat: 49.95 },
  { name: 'Тараз', lon: 71.37, lat: 42.9 },
]

const LEVEL_TEXT: Record<Level, string> = {
  OK: 'в норме',
  INFO: 'в норме',
  WARNING: 'есть риски',
  CRITICAL: 'нарушения',
}

interface Props {
  plants: PlantSummary[]
  selected: string
  onSelect: (id: string) => void
}

export function PlantMap({ plants, selected, onSelect }: Props) {
  const geo = useMemo(() => {
    const fc = region as unknown as FeatureCollection<MultiPolygon, { code: string }>
    const kz = fc.features.find((f) => f.properties.code === 'KZ') as Feature<MultiPolygon>
    const projection = geoConicConformal()
      .parallels([45, 53])
      .rotate([-67, 0])
      .fitExtent(
        [
          // Сверху запас под подписи площадок: Павлодар и Уральск у северной границы.
          [24, 84],
          [W - 24, H - 16],
        ],
        kz,
      )
    const path = geoPath(projection)
    const at = (lon: number, lat: number) => projection([lon, lat]) ?? [0, 0]
    return {
      kz: path(kz) ?? '',
      neighbors: fc.features.filter((f) => f.properties.code !== 'KZ').map((f) => path(f) ?? ''),
      at,
    }
  }, [])

  return (
    <div className="kz-map">
      <svg viewBox={`0 0 ${W} ${H}`} role="img" aria-label="Карта Казахстана с площадками">
        <defs>
          {(['OK', 'WARNING', 'CRITICAL'] as const).map((l) => (
            <radialGradient key={l} id={`halo-${l}`}>
              <stop offset="0%" stopColor={`var(--lvl-${l.toLowerCase()})`} stopOpacity="0.45" />
              <stop offset="100%" stopColor={`var(--lvl-${l.toLowerCase()})`} stopOpacity="0" />
            </radialGradient>
          ))}
        </defs>
        <rect width={W} height={H} className="map-water" />
        {geo.neighbors.map((d, i) => (
          <path key={i} d={d} className="map-neighbor" />
        ))}
        <path d={geo.kz} className="map-kz" />
        <text x={geo.at(50.3, 41.6)[0]} y={geo.at(50.3, 41.6)[1]} className="map-sea">
          Каспийское море
        </text>

        {plants.map((p) => {
          const [x, y] = geo.at(p.lon, p.lat)
          const l = p.level === 'INFO' ? 'OK' : p.level
          return <circle key={p.id} cx={x} cy={y} r={p.id === selected ? 120 : 90} fill={`url(#halo-${l})`} className="map-halo" />
        })}

        {CITIES.map((c) => {
          const [x, y] = geo.at(c.lon, c.lat)
          return (
            <g key={c.name} className={c.capital ? 'map-city capital' : 'map-city'}>
              <circle cx={x} cy={y} r={c.capital ? 4 : 2.5} />
              <text x={x + 6} y={y + 4}>
                {c.name}
              </text>
            </g>
          )
        })}
      </svg>

      {plants.map((p) => {
        const [x, y] = geo.at(p.lon, p.lat)
        const issues = p.criticalCount + p.warningCount
        return (
          <button
            key={p.id}
            className={`map-pin lvl-${p.level.toLowerCase()}${p.id === selected ? ' selected' : ''}`}
            style={{ left: `${(x / W) * 100}%`, top: `${(y / H) * 100}%` }}
            onClick={() => onSelect(p.id)}
            aria-pressed={p.id === selected}
            title={`${p.name}: ${LEVEL_TEXT[p.level]}`}
          >
            <span className="pin-label">
              <span className="pin-icon" aria-hidden>
                🏭
              </span>
              <span className="pin-text">
                <strong>{p.name}</strong>
                <span>{issues === 0 ? 'всё в норме' : `${LEVEL_TEXT[p.level]} · ${issues}`}</span>
              </span>
            </span>
            <span className="pin-dot" />
          </button>
        )
      })}
    </div>
  )
}
