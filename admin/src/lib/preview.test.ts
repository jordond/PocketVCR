import { describe, expect, test } from 'vitest'
import { type Facts, promoOnPlacement, shown } from './preview'

// Runs the cases of the app's PlacementShownTest
// (mobile/core/test/.../config/PlacementShownTest.kt) that hold under the preview's facts: the
// store open, nothing owned but a member's card, nothing put away, all stocked.

const now = Date.parse('2026-12-05T00:00:00Z')
const guest: Facts = { viewer: 'guest', now }
const member: Facts = { viewer: 'member', now }

const promo = (id: string, fields: Record<string, unknown> = {}) => ({
  id,
  target: 'pack:HorrorSleeves',
  placements: ['shelf_flyer'],
  ...fields,
})

const display = (promos: unknown[], placements: Record<string, unknown> = {}) => ({ store: { placements, promos } })

const shownId = (result: ReturnType<typeof shown>) => (result.kind === 'promo' ? result.promo.id : result.kind)

describe('what a placement shows', () => {
  test('nothing when the placement is switched off', () => {
    expect(shown(display([promo('a')], { shelf_flyer: { enabled: false } }), 'shelf_flyer', guest)).toEqual({
      kind: 'nothing',
      reason: 'the placement is switched off',
    })
  })

  test('a promo that passes', () => {
    expect(shownId(shown(display([promo('a')]), 'shelf_flyer', guest))).toBe('a')
  })

  test('not a promo on another placement', () => {
    expect(shownId(shown(display([promo('a', { placements: ['copy_ready'] })]), 'shelf_flyer', guest))).toBe('nothing')
  })

  test('not a promo whose target does not parse, falling through to the next', () => {
    const document = display([promo('a', { target: 'pack:Laserdisc' }), promo('b')])
    expect(shownId(shown(document, 'shelf_flyer', guest))).toBe('b')
  })

  test("not a promo whose audience is not the customer's", () => {
    expect(shownId(shown(display([promo('a', { audience: 'member' })]), 'shelf_flyer', guest))).toBe('nothing')
    expect(shownId(shown(display([promo('a', { audience: 'guest' })]), 'shelf_flyer', member))).toBe('nothing')
    expect(shownId(shown(display([promo('a', { audience: 'member' })]), 'shelf_flyer', member))).toBe('a')
  })

  test('not a promo outside its window, its to not in it', () => {
    expect(shownId(shown(display([promo('a', { from: '2026-12-06T00:00:00Z' })]), 'shelf_flyer', guest))).toBe(
      'nothing',
    )
    expect(shownId(shown(display([promo('a', { to: '2026-12-05T00:00:00Z' })]), 'shelf_flyer', guest))).toBe('nothing')
    expect(shownId(shown(display([promo('a', { from: '2026-12-05T00:00:00Z' })]), 'shelf_flyer', guest))).toBe('a')
  })

  test('not the card for a member, who has it', () => {
    const document = display([promo('card', { target: 'card' }), promo('b')])
    expect(shownId(shown(document, 'shelf_flyer', member))).toBe('b')
    expect(shownId(shown(document, 'shelf_flyer', guest))).toBe('card')
  })

  test('the first of two that pass', () => {
    expect(shownId(shown(display([promo('a'), promo('b')]), 'shelf_flyer', guest))).toBe('a')
  })

  test('on the store button with no promo, the store for everyone', () => {
    expect(shown(display([]), 'shelf_button', guest)).toMatchObject({ kind: 'built-in', target: { type: 'store' } })
    expect(shown(display([]), 'shelf_button', member)).toMatchObject({ kind: 'built-in', target: { type: 'store' } })
  })

  test('on the flyer and the store top with no promo, nothing', () => {
    expect(shown(display([]), 'shelf_flyer', guest).kind).toBe('nothing')
    expect(shown(display([]), 'store_top', guest).kind).toBe('nothing')
  })

  test('after a copy with no promo, the card for a guest and nothing for a member', () => {
    expect(shown(display([]), 'copy_ready', guest)).toMatchObject({ kind: 'built-in', target: { type: 'card' } })
    expect(shown(display([]), 'copy_ready', member).kind).toBe('nothing')
  })

  test('a placement with no entry is on, as in the app', () => {
    expect(shown({}, 'shelf_button', guest).kind).toBe('built-in')
  })
})

describe('whether a promo is shown, and why not', () => {
  const document = display([promo('first'), promo('later'), promo('soon', { from: '2026-12-10T00:00:00Z' })], {
    copy_ready: { enabled: false },
  })

  test('shown when it is the first that passes', () => {
    expect(promoOnPlacement(document, 0, 'shelf_flyer', guest)).toEqual({ shown: true })
  })

  test('not when an earlier promo is shown first', () => {
    expect(promoOnPlacement(document, 1, 'shelf_flyer', guest)).toEqual({
      shown: false,
      reason: 'first is earlier in the list and is shown first',
    })
  })

  test('not before it starts, saying when', () => {
    const result = promoOnPlacement(document, 2, 'shelf_flyer', guest)
    expect(result.shown).toBe(false)
    expect(!result.shown && result.reason).toMatch(/^it starts /)
  })

  test('not on a placement it is not on, or one switched off', () => {
    expect(promoOnPlacement(document, 0, 'shelf_button', guest)).toEqual({
      shown: false,
      reason: 'the promo is not on this placement',
    })
    const onCopy = display([promo('a', { placements: ['copy_ready'] })], { copy_ready: { enabled: false } })
    expect(promoOnPlacement(onCopy, 0, 'copy_ready', guest)).toEqual({
      shown: false,
      reason: 'the placement is switched off',
    })
  })
})
