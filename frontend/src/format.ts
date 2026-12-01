import type { Category, Level } from './types'

/** Иконка статуса: 🟢 норма, 🟡 отставание, 🔴 нарушение, ⚠️ риск для жителей. */
export function levelIcon(level: Level, category: Category): string {
  switch (level) {
    case 'OK':
      return '🟢'
    case 'INFO':
      return 'ℹ️'
    case 'WARNING':
      return category === 'HEAT_NETWORK' || category === 'SENSOR' ? '⚠️' : '🟡'
    case 'CRITICAL':
      return '🔴'
  }
}

export function hhmm(iso: string | null): string {
  return iso ? iso.slice(11, 16) : '—'
}

export function num(value: number, digits = 0): string {
  return value.toLocaleString('ru-RU', { minimumFractionDigits: digits, maximumFractionDigits: digits })
}

export const BOILER_COLORS: Record<number, string> = {
  1: '#2a9d8f',
  2: '#3a86ff',
  3: '#e76f51',
  4: '#b5838d',
}
