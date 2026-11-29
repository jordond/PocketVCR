import { soldPacks } from '@pocketvcr/shared'
import { describe, expect, test } from 'vitest'
import { AppStrings, packStrings } from './app-strings'
import { describeTarget, TargetGroups } from './targets'

const stringFiles = import.meta.glob<string>('../../../mobile/core/composeResources/values/*.xml', {
  query: '?raw',
  import: 'default',
  eager: true,
})

/**
 * Returns the text of a `<string>` as the app prints it. Undoes the XML entities and the escapes
 * Compose Multiplatform resources read (`\n`, `\t`, `\uXXXX`, and a backslash before a quote).
 */
function printed(text: string): string {
  return text
    .replace(/\\u([0-9a-fA-F]{4})/g, (_, hex: string) => String.fromCharCode(Number.parseInt(hex, 16)))
    .replace(/\\n/g, '\n')
    .replace(/\\t/g, '\t')
    .replace(/\\(['"\\])/g, '$1')
    .replace(/&lt;/g, '<')
    .replace(/&gt;/g, '>')
    .replace(/&quot;/g, '"')
    .replace(/&apos;/g, "'")
    .replace(/&amp;/g, '&')
}

function appStrings(): Map<string, string> {
  const strings = new Map<string, string>()
  for (const xml of Object.values(stringFiles)) {
    for (const [, name, text] of xml.matchAll(/<string\s+name="([^"]+)"[^>]*>([\s\S]*?)<\/string>/g)) {
      if (name !== undefined && text !== undefined) strings.set(name, printed(text))
    }
  }
  return strings
}

describe("the dashboard's copies of the app's strings", () => {
  const app = appStrings()

  test("reads the app's string files", () => {
    expect(Object.keys(stringFiles).some((path) => path.endsWith('/strings.xml'))).toBe(true)
    expect(app.size).toBeGreaterThan(Object.keys(AppStrings).length)
  })

  test.each(Object.entries(AppStrings))("%s is word for word the app's", (name, text) => {
    expect(app.get(name)).toBe(text)
  })
})

describe("the app's strings", () => {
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

  test("names targets as the app's store does", () => {
    expect(describeTarget('pack:HorrorSleeves')).toBe('Horror (sleeves pack)')
    expect(describeTarget('bundle:decks')).toBe('Every deck')
    expect(describeTarget('kind:sounds')).toBe('Sounds page')
    expect(describeTarget('own_the_store')).toBe('Own the store')
    expect(describeTarget('pack:Laserdisc')).toBe("pack:Laserdisc (not in this release's catalog)")
  })
})
