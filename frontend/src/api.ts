import type { Dashboard } from './types'

export async function fetchDashboard(): Promise<Dashboard> {
  const res = await fetch('/api/dashboard')
  if (!res.ok) throw new Error(`Сервер ответил ${res.status}`)
  return res.json()
}

export async function control(
  action: 'pause' | 'resume' | 'step' | 'reset' | 'speed',
  ticksPerSecond?: number,
): Promise<Dashboard> {
  const query = action === 'speed' ? `?ticksPerSecond=${ticksPerSecond}` : ''
  const res = await fetch(`/api/simulation/${action}${query}`, { method: 'POST' })
  if (!res.ok) throw new Error(`Сервер ответил ${res.status}`)
  return res.json()
}
