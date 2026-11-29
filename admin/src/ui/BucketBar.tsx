import { useId } from 'react'

/**
 * One stretch of the bar: buckets `min` to `max - 1`, named, or in no arm when `name` is null.
 */
export type BarSegment = { min: number; max: number; name: string | null; tone?: number }

/**
 * Fills of the arms, used in turn. The legend's words say which is which, never the colour alone.
 */
const Fills = ['fill-teal', 'fill-yellow', 'fill-magenta', 'fill-ink-soft', 'fill-magenta-light', 'fill-teal-light']
const Swatches = ['bg-teal', 'bg-yellow', 'bg-magenta', 'bg-ink-soft', 'bg-magenta-light', 'bg-teal-light']

const buckets = (segment: BarSegment) =>
  segment.max - segment.min === 1 ? `bucket ${segment.min}` : `buckets ${segment.min} to ${segment.max - 1}`

/**
 * Draws the 100 buckets as one bar. Each named stretch gets its own fill, and each stretch in no
 * arm is hatched and named "in no arm" (or `gapName`). The bar is an SVG drawn with attributes and
 * classes, since the content security policy refuses inline styles. A legend under it describes
 * each stretch in words, so the bar is never the only way to read it.
 */
export function BucketBar({
  label,
  segments,
  gapName = 'In no arm',
}: {
  label: string
  segments: BarSegment[]
  gapName?: string
}) {
  const id = useId()
  const hatch = `${id}-hatch`
  const tone = (segment: BarSegment, index: number) => (segment.tone ?? index) % Fills.length
  return (
    <figure className="flex flex-col gap-2">
      <svg
        viewBox="0 0 100 8"
        preserveAspectRatio="none"
        role="img"
        aria-label={`${label}: ${segments.map((segment) => `${segment.name ?? gapName}, ${buckets(segment)}`).join('; ')}`}
        className="h-8 w-full rounded-xs border-3 border-ink bg-white"
      >
        <defs>
          <pattern id={hatch} width="2" height="2" patternUnits="userSpaceOnUse" patternTransform="rotate(45)">
            <rect width="2" height="2" className="fill-white" />
            <rect width="0.6" height="2" className="fill-muted" />
          </pattern>
        </defs>
        {segments.map((segment, index) => (
          <rect
            key={`${segment.min}-${segment.name ?? 'gap'}`}
            x={segment.min}
            y={0}
            width={segment.max - segment.min}
            height={8}
            fill={segment.name === null ? `url(#${hatch})` : undefined}
            className={segment.name === null ? '' : `${Fills[tone(segment, index)]} stroke-ink`}
            strokeWidth={segment.name === null ? 0 : 0.3}
            vectorEffect="non-scaling-stroke"
          >
            <title>{`${segment.name ?? gapName}: ${buckets(segment)}`}</title>
          </rect>
        ))}
      </svg>
      <figcaption>
        <ul className="flex flex-wrap gap-x-4 gap-y-1 text-sm">
          {segments.map((segment, index) => (
            <li key={`${segment.min}-${segment.name ?? 'gap'}`} className="flex items-center gap-2">
              <span
                aria-hidden="true"
                className={`inline-block size-3 rounded-xs border-2 border-ink ${segment.name === null ? 'bg-white' : Swatches[tone(segment, index)]}`}
              />
              <span>
                <strong>{segment.name ?? gapName}</strong>: {buckets(segment)} ({segment.max - segment.min}%)
              </span>
            </li>
          ))}
        </ul>
      </figcaption>
    </figure>
  )
}
