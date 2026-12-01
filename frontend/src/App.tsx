import { useCallback, useEffect, useRef, useState } from 'react'
import { control, fetchDashboard, fetchPlants, type ControlAction } from './api'
import type { Dashboard, PlantSummary } from './types'
import { Header } from './components/Header'
import { PlantsPanel } from './components/PlantsPanel'
import { StatusPanel } from './components/StatusPanel'
import { BoilerCard } from './components/BoilerCard'
import { Charts } from './components/Charts'
import { EventLog } from './components/EventLog'

const POLL_MS = 1000

/** Выбранная площадка живёт в адресе (#uralsk), чтобы ссылкой можно было поделиться. */
function plantFromHash() {
  return decodeURIComponent(window.location.hash.slice(1))
}

export default function App() {
  const [plants, setPlants] = useState<PlantSummary[]>([])
  const [plant, setPlant] = useState(plantFromHash)
  const [data, setData] = useState<Dashboard | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [slow, setSlow] = useState(false)
  const plantRef = useRef(plant)
  plantRef.current = plant

  // Пустой или неизвестный код в адресе → первая площадка.
  const current = plants.find((p) => p.id === plant)?.id ?? plants[0]?.id ?? plant

  const refresh = useCallback(async () => {
    try {
      const list = await fetchPlants()
      setPlants(list)
      const pick = () => list.find((p) => p.id === plantRef.current)?.id ?? list[0]?.id ?? ''
      const dashboard = await fetchDashboard(pick())
      // Пока шёл запрос, сотрудник мог переключиться на другую площадку — такой ответ не показываем.
      if (dashboard.plantId === pick()) setData(dashboard)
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

  // Бесплатный сервер засыпает без посетителей; первый ответ может идти до минуты.
  useEffect(() => {
    const id = setTimeout(() => setSlow(true), 4000)
    return () => clearTimeout(id)
  }, [])

  useEffect(() => {
    const onHash = () => setPlant(plantFromHash())
    window.addEventListener('hashchange', onHash)
    return () => window.removeEventListener('hashchange', onHash)
  }, [])

  const select = (id: string) => {
    if (id === current) return
    window.location.hash = id
    setPlant(id)
    plantRef.current = id
    refresh()
  }

  const act = async (action: ControlAction, speed?: number) => {
    try {
      setData(await control(action, current, speed))
    } catch (e) {
      setError(e instanceof Error ? e.message : String(e))
    }
  }

  const shown = data && data.plantId === current ? data : null
  if (!shown) {
    return (
      <div className="loading">
        {error
          ? `Нет связи с бэкендом: ${error}. Запущен ли Spring Boot на :8080?`
          : slow
            ? 'Сервер просыпается после простоя — это может занять до минуты…'
            : 'Загрузка…'}
      </div>
    )
  }

  const required = shown.nmu.phase === 'NONE' ? null : shown.nmu.requiredReductionPct
  const active = plants.find((p) => p.id === current)

  return (
    <div className="app">
      <Header data={shown} plants={plants} selected={current} onSelect={select} onControl={act} />
      {error && <div className="error">Ошибка связи: {error}</div>}

      <main className="layout">
        <section className="col-main">
          <PlantsPanel plants={plants} selected={current} onSelect={select} />
          {active && (
            <h2 className="plant-heading">
              {active.name} <span className="muted">· {active.city}</span>
            </h2>
          )}
          <StatusPanel statuses={shown.statuses} />
          <div className="boilers">
            {shown.boilers.map((b) => (
              <BoilerCard key={b.id} boiler={b} requiredPct={required} nmuActive={shown.nmu.phase === 'ACTIVE'} />
            ))}
          </div>
          <Charts data={shown} />
        </section>
        <aside className="col-side">
          <EventLog events={shown.events} />
        </aside>
      </main>
    </div>
  )
}
