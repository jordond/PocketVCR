import { PlacementStyles, Placements } from '@pocketvcr/shared'
import { describe, expect, test } from 'vitest'
import { PlacementMetadata } from './config-metadata'

describe('the placement registry', () => {
  test.each(Placements)('has an entry for %s, the placement the schema names', (placement) => {
    const meta = PlacementMetadata[placement]

    expect(meta).toBeDefined()
    expect(meta.key).toBe(placement)
    expect(meta.title).not.toBe('')
    expect(meta.description).not.toBe('')
    expect(meta.appDefault).not.toBe('')
  })

  test('names no placement the schema does not', () => {
    expect(Object.keys(PlacementMetadata).sort()).toEqual([...Placements].sort())
  })

  test.each(Placements)('offers %s exactly the styles the publish check allows, each in words', (placement) => {
    const styles = PlacementMetadata[placement].styles

    expect(styles.map((style) => style.value)).toEqual(PlacementStyles[placement])
    for (const style of styles) expect(style.label).not.toBe(style.value)
  })
})
