import { useId } from 'react'

/** Линия пульса логотипа (viewBox 64×64). */
const PULSE = 'M2 32H18L24 18L32 46L38 26L42 32H62'

/**
 * Логотип Eco Pulse: кольцо — датчик, пульс выходит за его пределы.
 * Зазор вокруг пульса вырезан маской, поэтому знак смотрится на любом фоне.
 */
export function Logo({ size = 32 }: { size?: number }) {
  const mask = useId()
  return (
    <svg width={size} height={size} viewBox="0 0 64 64" role="img" aria-label="Eco Pulse">
      <mask id={mask}>
        <rect width="64" height="64" fill="#fff" />
        <path d={PULSE} fill="none" stroke="#000" strokeWidth="11" strokeLinecap="round" strokeLinejoin="round" />
      </mask>
      <circle cx="32" cy="32" r="24" fill="none" stroke="currentColor" strokeWidth="5" mask={`url(#${mask})`} />
      <path d={PULSE} fill="none" stroke="currentColor" strokeWidth="4.5" strokeLinecap="round" strokeLinejoin="round" />
    </svg>
  )
}
