import { useCallback, useEffect, useState } from 'react'
import { control, fetchDashboard } from './api'
import type { Dashboard } from './types'
import { Header } from './components/Header'
import { StatusPanel } from './components/StatusPanel'
import { BoilerCard } from './components/BoilerCard'
import { Charts } from './components/Charts'
import { EventLog } from './components/EventLog'

const POLL_MS = 1000

export default function App() {
  const [data, setData] = useState<Dashboard | null>(null)
  const [error, setError] = useState<string | null>(null)

  const refresh = useCallback(async () => {
    try {
      setData(await fetchDashboard())
      setError(null)
    } catch (e) {
      setError(e instanceof Error ? e.message : String(e))
    }
  }, [])

  useEffect(() => {
    refresh()
    const id = setInterval(refresh, POLL_MS)
    return () => clearInterval(id)
  }, [refresh])

  const act = async (action: Parameters<typeof control>[0], speed?: number) => {
    try {
      setData(await control(action, speed))
    } catch (e) {
      setError(e instanceof Error ? e.message : String(e))
    }
  }

  if (!data) {
    return (
      <div className="loading">
        {error ? `Нет связи с бэкендом: ${error}. Запущен ли Spring Boot на :8080?` : 'Загрузка…'}
      </div>
    )
  }

  const required = data.nmu.phase === 'NONE' ? null : data.nmu.requiredReductionPct

  return (
    <div className="app">
      <Header data={data} onControl={act} />
      {error && <div className="error">Ошибка связи: {error}</div>}

      <main className="layout">
        <section className="col-main">
          <StatusPanel statuses={data.statuses} />
          <div className="boilers">
            {data.boilers.map((b) => (
              <BoilerCard key={b.id} boiler={b} requiredPct={required} nmuActive={data.nmu.phase === 'ACTIVE'} />
            ))}
          </div>
          <Charts data={data} />
        </section>
        <aside className="col-side">
          <EventLog events={data.events} />
        </aside>
      </main>
    </div>
  )
}
