import { afterEach, describe, expect, test } from 'vitest'
import { readSavedDraft, writeSavedDraft } from './draft-session'

afterEach(() => sessionStorage.clear())

const saved = { baseVersion: 3, base: { a: 1 }, draft: { a: 2 } }

describe('the saved draft', () => {
  test('reads back as it was kept, and is gone once forgotten', () => {
    writeSavedDraft(saved)
    expect(readSavedDraft()).toEqual(saved)
    writeSavedDraft(null)
    expect(readSavedDraft()).toBeNull()
  })

  test('is none when nothing was kept', () => {
    expect(readSavedDraft()).toBeNull()
  })

  test('is none when what is kept is not JSON, or not a saved draft', () => {
    const key = (() => {
      writeSavedDraft(saved)
      return sessionStorage.key(0) ?? ''
    })()
    for (const text of ['{not json', '"a draft"', '[]', JSON.stringify({ ...saved, baseVersion: 'v3' })]) {
      sessionStorage.setItem(key, text)
      expect(readSavedDraft()).toBeNull()
    }
    sessionStorage.setItem(key, JSON.stringify({ base: {}, draft: {} }))
    expect(readSavedDraft()).toBeNull()
  })

  test('is none, and is let be, when the storage refuses', () => {
    const refusing = {
      getItem: () => {
        throw new Error('blocked')
      },
      setItem: () => {
        throw new Error('full')
      },
      removeItem: () => {
        throw new Error('blocked')
      },
    } as unknown as Storage
    expect(readSavedDraft(refusing)).toBeNull()
    expect(() => writeSavedDraft(saved, refusing)).not.toThrow()
    expect(() => writeSavedDraft(null, refusing)).not.toThrow()
  })

  test('takes a draft never published, made from no version', () => {
    const first = { baseVersion: null, base: {}, draft: { conditions: [] } }
    writeSavedDraft(first)
    expect(readSavedDraft()).toEqual(first)
  })
})
