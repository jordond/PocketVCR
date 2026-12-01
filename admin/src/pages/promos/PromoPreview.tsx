import { type Placement, Placements, parseTarget, type StoreTarget } from '@pocketvcr/shared'
import { type ReactNode, useState } from 'react'
import { AppStrings } from '../../lib/app-strings'
import { PlacementMetadata } from '../../lib/config-metadata'
import type { JsonObject } from '../../lib/json'
import type { DraftPromo } from '../../lib/promo-draft'
import { promoOnPlacement, type Viewer } from '../../lib/preview'
import { targetLine, targetName } from '../../lib/targets'
import { Tag } from '../../ui/Tag'
import { Tabs } from '../../ui/Tabs'
import { TagWords } from './PromoForm'

/**
 * Draws each placement `promo` sits on, as a guest or a member sees it now: the flyer over the
 * shelf, the tag on the store button, the offer on the copy's done step. Uses the app's look and
 * its own words (`lib/app-strings.ts`), and is labelled as a preview, not a copy of the app.
 * When the app would not show the promo, it says so and why, and marks the drawing "Not shown".
 * Prices are a placeholder.
 */
export function PromoPreview({
  draft,
  promo,
  index,
  now,
}: {
  draft: JsonObject
  promo: DraftPromo
  index: number
  now: number
}) {
  const [viewer, setViewer] = useState<Viewer>('guest')
  const placements = Placements.filter((key) => Array.isArray(promo.placements) && promo.placements.includes(key))
  const target = typeof promo.target === 'string' ? parseTarget(promo.target) : null
  return (
    <section aria-label="Preview" className="flex flex-col gap-3">
      <h2 className="font-display text-base leading-[18px]">Preview</h2>
      <p className="text-sm text-muted">Draws each placement as it is now in the draft. This is not the app itself.</p>
      <Tabs
        label="Seen by"
        value={viewer}
        onChange={setViewer}
        tabs={[
          { value: 'guest', label: 'A guest' },
          { value: 'member', label: 'A member' },
        ]}
      >
        {placements.length === 0 ? (
          <p className="text-muted">Pick a placement to see it here.</p>
        ) : target === null ? (
          <p className="text-muted">Pick a target from the catalog to see it here.</p>
        ) : (
          <div className="flex flex-wrap gap-6 xl:flex-col">
            {placements.map((placement) => (
              <PlacementPreview
                key={placement}
                placement={placement}
                outcome={promoOnPlacement(draft, index, placement, { viewer, now })}
                promo={promo}
                target={target}
                member={viewer === 'member'}
              />
            ))}
          </div>
        )}
      </Tabs>
    </section>
  )
}

function PlacementPreview({
  placement,
  outcome,
  promo,
  target,
  member,
}: {
  placement: Placement
  outcome: { shown: true } | { shown: false; reason: string }
  promo: DraftPromo
  target: StoreTarget
  member: boolean
}) {
  const tag = typeof promo.tag === 'string' && promo.tag !== 'none' ? TagWords[promo.tag] : undefined
  return (
    <figure className="flex w-[280px] flex-col gap-2">
      <figcaption className="flex flex-col gap-1">
        <span className="font-bold">{PlacementMetadata[placement].title}</span>
        <span className={`text-sm ${outcome.shown ? 'text-teal-deep' : 'text-danger'}`}>
          {outcome.shown ? '✔ Shown now' : `✖ Not shown now: ${outcome.reason}`}
        </span>
      </figcaption>
      <div
        className={`relative overflow-hidden rounded-lg border-4 border-ink ${outcome.shown ? 'shadow-md' : 'border-dashed'}`}
      >
        {!outcome.shown && (
          <span className="absolute top-2 right-2 z-10">
            <Tag tone="danger">Not shown</Tag>
          </span>
        )}
        {placement === 'shelf_flyer' && (
          <Shelf>
            <StoreRow name={targetName(target)} overline={tag} dismissible={promo.dismissible !== false} />
          </Shelf>
        )}
        {placement === 'shelf_button' && <Shelf tagged />}
        {placement === 'copy_ready' && (
          <CopyReady
            name={target.type === 'card' && !member ? AppStrings.export_offer_card_title : targetName(target)}
            line={target.type === 'card' && !member ? AppStrings.export_offer_card_line : targetLine(target, member)}
          />
        )}
        {placement === 'store_top' && (
          <div className="flex h-[200px] flex-col justify-center gap-2 bg-yellow p-4">
            <p className="font-display text-xl leading-6">{AppStrings.store_title}</p>
            <p className="text-sm">This release draws nothing for a promo here. The store keeps its own banner.</p>
          </div>
        )}
      </div>
    </figure>
  )
}

/**
 * Draws the shelf: its title on the aisle's teal, two sleeves, and the foot strip
 * with the store button.
 */
function Shelf({ children, tagged = false }: { children?: ReactNode; tagged?: boolean }) {
  return (
    <div className="flex flex-col bg-teal-light">
      <p className="px-4 pt-4 font-display text-xl leading-6 [text-shadow:2px_2px_0_var(--color-white)]">
        {AppStrings.shelf_title}
      </p>
      <div className="flex flex-col gap-3 p-4">
        {children}
        <div aria-hidden="true" className="grid grid-cols-2 gap-3">
          <div className="h-16 rounded-xs border-3 border-ink bg-white shadow-sm" />
          <div className="h-16 rounded-xs border-3 border-ink bg-white shadow-sm" />
        </div>
      </div>
      <div className="flex items-center gap-3 border-t-3 border-ink bg-yellow p-3">
        <span className="flex-1 rounded-full border-3 border-ink bg-magenta px-3 py-2 text-center font-display text-[13px] leading-4 text-white shadow-sm">
          {AppStrings.shelf_add}
        </span>
        <span className="relative">
          <span
            role="img"
            aria-label={AppStrings.shelf_store}
            className="flex size-11 items-center justify-center rounded-full border-3 border-ink bg-yellow shadow-sm"
          >
            <svg viewBox="0 0 24 24" className="size-5 fill-ink" aria-hidden="true">
              <path d="M8 7V6a4 4 0 0 1 8 0v1h4l-1 14H5L4 7h4Zm2 0h4V6a2 2 0 0 0-4 0v1Z" />
            </svg>
          </span>
          {tagged && (
            <span className="absolute -top-3 -right-2">
              <Tag tone="white">{AppStrings.shelf_store_new}</Tag>
            </span>
          )}
        </span>
      </div>
    </div>
  )
}

/**
 * Draws a row of the store: art, the tag's words over the name, a price placeholder
 * and the close button.
 */
function StoreRow({
  name,
  overline,
  dismissible,
}: {
  name: string
  overline: string | undefined
  dismissible: boolean
}) {
  return (
    <div className="flex items-center gap-3 rounded-xs border-3 border-ink bg-white p-2 shadow-sm">
      <span aria-hidden="true" className="size-12 shrink-0 rounded-xs border-2 border-ink bg-yellow" />
      <span className="flex min-w-0 flex-1 flex-col">
        {overline !== undefined && <span className="text-xs leading-4 font-bold text-magenta-deep">{overline}</span>}
        <span className="truncate font-display text-[13px] leading-4">{name}</span>
      </span>
      <PricePlaceholder />
      {dismissible && (
        <span role="img" aria-label={AppStrings.flyer_put_away} className="font-display text-lg leading-none">
          ×
        </span>
      )}
    </div>
  )
}

/**
 * Draws the copy's done step on the night background: the title, the sticker, and the offer
 * under the save buttons.
 */
function CopyReady({ name, line }: { name: string; line: string }) {
  return (
    <div className="flex flex-col gap-3 bg-ink p-4 text-paper">
      <p className="font-display text-xl leading-6">{AppStrings.export_title_done}</p>
      <span className="self-start">
        <Tag>{AppStrings.export_fresh_copy}</Tag>
      </span>
      <div aria-hidden="true" className="h-9 rounded-full border-3 border-paper" />
      <div className="flex items-center gap-3 rounded-xs border-3 border-ink-deep bg-yellow p-2 text-ink shadow-rail">
        <span aria-hidden="true" className="size-12 shrink-0 rounded-xs border-2 border-ink bg-white" />
        <span className="flex min-w-0 flex-1 flex-col">
          <span className="font-display text-[13px] leading-4">{name}</span>
          <span className="text-xs leading-4">{line}</span>
        </span>
        <PricePlaceholder />
      </div>
    </div>
  )
}

function PricePlaceholder() {
  return (
    <span className="shrink-0 rounded-xs border-2 border-ink bg-white px-1.5 font-display text-xs leading-4 text-muted">
      Price
    </span>
  )
}
