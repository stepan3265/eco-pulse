import type { Dashboard, PlantSummary } from './types'

/**
 * Адрес бэкенда. Локально пустой: запросы идут на тот же сервер (или через прокси Vite).
 * На Vercel задаётся переменной VITE_API_URL, например https://eco-pulse-api.onrender.com
 */
const API = (import.meta.env.VITE_API_URL ?? '').replace(/\/$/, '')

export type ControlAction = 'pause' | 'resume' | 'step' | 'reset' | 'speed'

async function json<T>(res: Response): Promise<T> {
  if (!res.ok) throw new Error(`Сервер ответил ${res.status}`)
  return res.json()
}

export async function fetchPlants(): Promise<PlantSummary[]> {
  return json(await fetch(`${API}/api/plants`))
}

export async function fetchDashboard(plant: string): Promise<Dashboard> {
  return json(await fetch(`${API}/api/dashboard?plant=${encodeURIComponent(plant)}`))
}

/** Управление общими модельными часами; в ответ — дашборд выбранной площадки. */
export async function control(action: ControlAction, plant: string, ticksPerSecond?: number): Promise<Dashboard> {
  const params = new URLSearchParams({ plant })
  if (action === 'speed' && ticksPerSecond) params.set('ticksPerSecond', String(ticksPerSecond))
  return json(await fetch(`${API}/api/simulation/${action}?${params}`, { method: 'POST' }))
}
