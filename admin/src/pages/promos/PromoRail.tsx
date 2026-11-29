import type { RailItem } from '../../editor/SortableRail'
import { type DraftPromo, PromoStatusLabel, type PromoStatus, promoStatus } from '../../lib/promo-draft'
import { count } from '../../lib/format'
import { describeTarget } from '../../lib/targets'
import { Tag, type TagTone } from '../../ui/Tag'

const StatusTone: Record<PromoStatus, TagTone> = {
  live: 'teal',
  scheduled: 'yellow',
  ended: 'white',
  'off-catalog': 'danger',
  nowhere: 'danger',
}

/**
 * The rail row of `promo` (null for an entry that is not a promo): its id, its target, where it
 * stands at `now`, and how many `problems` it has.
 */
export function promoRailItem(promo: DraftPromo | null, now: number, problems: number): RailItem {
  const status = promo === null ? null : promoStatus(promo, now)
  return {
    id: promo?.id ?? null,
    name: promo === null ? 'the entry that is not a promo' : promo.id === '' ? 'the promo with no id' : promo.id,
    title: promo === null ? 'Not a promo' : promo.id === '' ? 'No id yet' : promo.id,
    detail:
      promo === null
        ? 'An entry the form cannot edit'
        : typeof promo.target === 'string'
          ? describeTarget(promo.target)
          : 'No target',
    tags: (
      <>
        {status !== null && <Tag tone={StatusTone[status]}>{PromoStatusLabel[status]}</Tag>}
        {problems > 0 && <Tag tone="danger">{count(problems, 'problem')}</Tag>}
      </>
    ),
  }
}
