import {
  CartesianGrid,
  Legend,
  Line,
  LineChart,
  ReferenceLine,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts'
import type { ReactElement } from 'react'
import type { Dashboard } from '../types'
import { BOILER_COLORS, hhmm } from '../format'

const AXIS = { fontSize: 12, fill: 'var(--muted)' }

export function Charts({ data }: { data: Dashboard }) {
  const ids = data.boilers.map((b) => b.id)
  const so2Limit = data.boilers[0]?.limitMg.SO2 ?? 1500
  const required = data.nmu.phase === 'NONE' ? null : data.nmu.requiredReductionPct

  const rows = data.history.map((h) => {
    const row: Record<string, number | string | null> = {
      t: hhmm(h.time),
      ret: round(h.returnTempC, 1),
      sched: round(h.returnScheduleTempC, 1),
      indoor: round(h.indoorTempC, 2),
    }
    for (const id of ids) {
      const b = h.boilers[id]
      row[`so2_${id}`] = Math.round(b.concentrationMg.SO2)
      row[`red_${id}`] = b.reductionPct === null ? null : round(b.reductionPct, 1)
    }
    return row
  })

  return (
    <div className="charts">
      <ChartPanel title="SO₂ на трубах, мг/м³" hint="Пунктир — норматив из разрешения">
        <LineChart data={rows}>
          <CartesianGrid stroke="var(--grid)" />
          <XAxis dataKey="t" tick={AXIS} minTickGap={30} />
          <YAxis tick={AXIS} domain={[1000, 1900]} width={48} />
          <Tooltip contentStyle={tooltipStyle} />
          <Legend />
          <ReferenceLine y={so2Limit} stroke="var(--bad)" strokeDasharray="6 4" />
          {ids.map((id) => (
            <Line key={id} dataKey={`so2_${id}`} name={`Источник №${id}`} stroke={BOILER_COLORS[id]} dot={false} isAnimationActive={false} />
          ))}
        </LineChart>
      </ChartPanel>

      <ChartPanel title="Снижение выбросов в режиме НМУ, %" hint="Пунктир — требование Казгидромета">
        <LineChart data={rows}>
          <CartesianGrid stroke="var(--grid)" />
          <XAxis dataKey="t" tick={AXIS} minTickGap={30} />
          <YAxis tick={AXIS} domain={[-40, 40]} width={40} />
          <Tooltip contentStyle={tooltipStyle} />
          <Legend />
          {required !== null && <ReferenceLine y={required} stroke="var(--good)" strokeDasharray="6 4" />}
          <ReferenceLine y={0} stroke="var(--muted)" />
          {ids.map((id) => (
            <Line key={id} dataKey={`red_${id}`} name={`Котёл №${id}`} stroke={BOILER_COLORS[id]} dot={false} connectNulls={false} isAnimationActive={false} />
          ))}
        </LineChart>
      </ChartPanel>

      <ChartPanel title="Обратная линия тепловой сети, °C" hint="Если вода возвращается холоднее графика — дома недополучают тепло">
        <LineChart data={rows}>
          <CartesianGrid stroke="var(--grid)" />
          <XAxis dataKey="t" tick={AXIS} minTickGap={30} />
          <YAxis yAxisId="ret" tick={AXIS} domain={['dataMin - 2', 'dataMax + 2']} width={40} />
          <YAxis yAxisId="in" orientation="right" tick={AXIS} domain={[18, 20.5]} width={40} />
          <Tooltip contentStyle={tooltipStyle} />
          <Legend />
          <Line yAxisId="ret" dataKey="sched" name="По графику" stroke="var(--muted)" strokeDasharray="6 4" dot={false} isAnimationActive={false} />
          <Line yAxisId="ret" dataKey="ret" name="Факт" stroke="#3a86ff" dot={false} isAnimationActive={false} />
          <Line yAxisId="in" dataKey="indoor" name="В квартирах (оценка)" stroke="#f4a261" dot={false} isAnimationActive={false} />
        </LineChart>
      </ChartPanel>
    </div>
  )
}

function ChartPanel({ title, hint, children }: { title: string; hint: string; children: ReactElement }) {
  return (
    <section className="panel chart">
      <h2>{title}</h2>
      <p className="muted small">{hint}</p>
      <div className="chart-box">
        <ResponsiveContainer width="100%" height="100%">
          {children}
        </ResponsiveContainer>
      </div>
    </section>
  )
}

const tooltipStyle = {
  background: 'var(--panel)',
  border: '1px solid var(--border)',
  borderRadius: 8,
  color: 'var(--text)',
}

function round(v: number, digits: number): number {
  const k = 10 ** digits
  return Math.round(v * k) / k
}
