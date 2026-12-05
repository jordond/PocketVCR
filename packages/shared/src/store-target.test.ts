import { describe, expect, test } from 'vite-plus/test'
import { catalog, PackKinds, soldPacks } from './catalog'
import { parseTarget } from './store-target'

describe('the catalog', () => {
  test('lists the kinds in the order the store does', () => {
    expect(catalog.kinds).toEqual([...PackKinds])
  })

  test("has one included pack of each kind, and a product for every pack but those and the members' ones", () => {
    for (const kind of PackKinds) {
      expect(catalog.packs.filter((pack) => pack.kind === kind && pack.included)).toHaveLength(1)
    }
    for (const pack of catalog.packs) {
      expect(pack.product === null).toBe(pack.included || pack.members)
      expect(pack.included && pack.members).toBe(false)
    }
  })

  test("sells no members' pack", () => {
    expect(catalog.packs.filter((pack) => pack.members).map((pack) => pack.name)).toEqual([
      'MembersDeck',
      'MembersCase',
    ])
    expect(soldPacks.some((pack) => pack.members)).toBe(false)
  })

  test('sells sixteen packs, and its other items are all targets', () => {
    expect(soldPacks).toHaveLength(16)
    expect(catalog.items.map((item) => parseTarget(item.target)?.type)).toEqual([
      'card',
      'own_the_store',
      'bundle',
      'bundle',
      'bundle',
      'bundle',
    ])
  })
})

describe('parseTarget', () => {
  test('reads every form', () => {
    expect(parseTarget('store')).toEqual({ type: 'store', text: 'store' })
    expect(parseTarget('card')).toEqual({ type: 'card', text: 'card' })
    expect(parseTarget('own_the_store')).toEqual({ type: 'own_the_store', text: 'own_the_store' })
    expect(parseTarget('kind:sounds')).toEqual({ type: 'category', text: 'kind:sounds', kind: 'sounds' })
    expect(parseTarget('bundle:decks')).toEqual({ type: 'bundle', text: 'bundle:decks', kind: 'decks' })
    expect(parseTarget('pack:HorrorSleeves')).toMatchObject({
      type: 'pack',
      pack: { name: 'HorrorSleeves', kind: 'sleeves' },
    })
  })

  test('names every sold pack', () => {
    for (const pack of soldPacks) expect(parseTarget(`pack:${pack.name}`)).not.toBeNull()
  })

  test('is null for what this release cannot name', () => {
    for (const text of ['', 'rental_card', 'Card', 'kind:discs', 'bundle:', 'pack:Laserdisc', 'pack:horrorsleeves']) {
      expect(parseTarget(text)).toBeNull()
    }
  })

  test('is null for a pack that comes with the app or with the card', () => {
    for (const pack of catalog.packs.filter((unsold) => unsold.included || unsold.members)) {
      expect(parseTarget(`pack:${pack.name}`)).toBeNull()
    }
  })
})
