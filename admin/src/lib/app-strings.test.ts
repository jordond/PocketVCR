import { soldPacks } from '@pocketvcr/shared'
import { describe, expect, test } from 'vitest'
import { AppStrings, packStrings } from './app-strings'
import { describeTarget, TargetGroups } from './targets'

/** The app's string files, read as text by the test run. */
const files = import.meta.glob<string>('../../../mobile/core/composeResources/values/strings*.xml', {
  query: '?raw',
  import: 'default',
  eager: true,
})

/** The app's English strings, every `values/strings*.xml`, by name. */
function appStrings(): Map<string, string> {
  const strings = new Map<string, string>()
  for (const xml of Object.values(files)) {
    for (const [, name, text] of xml.matchAll(/<string name="([^"]+)">([\s\S]*?)<\/string>/g)) {
      strings.set(name ?? '', unescape(text ?? ''))
    }
  }
  return strings
}

/** Android's escapes in a string resource, undone. */
const unescape = (text: string): string =>
  text.replace(/\\'/g, "'").replace(/\\"/g, '"').replace(/&amp;/g, '&').replace(/&lt;/g, '<').replace(/&gt;/g, '>')

describe("the app's strings", () => {
  const strings = appStrings()

  test.each(Object.entries(AppStrings))('%s is copied as the app has it', (name, text) => {
    expect(strings.get(name)).toBe(text)
  })

  test.each(soldPacks.map((pack) => pack.name))('has the name and line of %s, a pack a target can name', (pack) => {
    expect(packStrings(pack)).not.toBeNull()
  })
})

describe('the target picker', () => {
  const offered = TargetGroups.flatMap((group) => group.options.map((option) => option.value))

  test('offers every sold pack and no pack that comes with the app', () => {
    for (const pack of soldPacks) expect(offered).toContain(`pack:${pack.name}`)
    expect(offered).not.toContain('pack:Rental')
    expect(offered).not.toContain('pack:Vhs')
  })

  test('offers each target once, each one the publish check takes', () => {
    expect(new Set(offered).size).toBe(offered.length)
    for (const target of offered) expect(describeTarget(target)).not.toContain('not in this release')
  })

  test('names targets as the app’s store does', () => {
    expect(describeTarget('pack:HorrorSleeves')).toBe('Horror (sleeves pack)')
    expect(describeTarget('bundle:decks')).toBe('Every deck')
    expect(describeTarget('kind:sounds')).toBe('Sounds page')
    expect(describeTarget('own_the_store')).toBe('Own the store')
    expect(describeTarget('pack:Laserdisc')).toBe("pack:Laserdisc (not in this release's catalog)")
  })
})
