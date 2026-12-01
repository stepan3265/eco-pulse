// Типы ответа GET /api/dashboard — зеркало DashboardDto на бэкенде.

export type Pollutant = 'SO2' | 'NOX' | 'DUST'
export type Level = 'OK' | 'INFO' | 'WARNING' | 'CRITICAL'
export type Category = 'NMU_COMPLIANCE' | 'NORMATIVE' | 'HEAT_NETWORK' | 'SENSOR'
export type NmuPhase = 'NONE' | 'ANNOUNCED' | 'ACTIVE' | 'ENDED'

export const POLLUTANT_LABEL: Record<Pollutant, string> = {
  SO2: 'SO₂',
  NOX: 'NOx',
  DUST: 'Пыль',
}

export interface Nmu {
  phase: NmuPhase
  announcedAt: string | null
  from: string | null
  to: string | null
  regime: number
  requiredReductionPct: number
}

export interface Network {
  time: string
  outdoorTempC: number
  supplyTempC: number
  returnTempC: number
  returnScheduleTempC: number
  indoorTempEstimateC: number
}

export interface Boiler {
  id: number
  name: string
  sourceName: string
  ratedMw: number
  plannedLoadMw: number
  actualLoadMw: number
  reductionPct: number | null
  concentrationMg: Record<Pollutant, number>
  limitMg: Record<Pollutant, number>
}

export interface Status {
  key: string
  category: Category
  level: Level
  subject: string
  message: string
  since: string
}

export type AlertEvent = Omit<Status, 'since'> & { time: string }

export interface BoilerPoint {
  actualLoadMw: number
  plannedLoadMw: number
  concentrationMg: Record<Pollutant, number>
  reductionPct: number | null
}

export interface HistoryPoint {
  time: string
  outdoorTempC: number
  returnTempC: number
  returnScheduleTempC: number
  indoorTempC: number
  boilers: Record<string, BoilerPoint>
}

export interface Dashboard {
  plantId: string
  time: string
  running: boolean
  finished: boolean
  ticksPerSecond: number
  nmu: Nmu
  network: Network
  boilers: Boiler[]
  statuses: Status[]
  events: AlertEvent[]
  history: HistoryPoint[]
}

/** Площадка сотрудника на карте — зеркало PlantSummaryDto. */
export interface PlantSummary {
  id: string
  name: string
  city: string
  lat: number
  lon: number
  level: Level
  criticalCount: number
  warningCount: number
  nmuPhase: NmuPhase
}
