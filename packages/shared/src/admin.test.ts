import { describe, expect, test } from 'vite-plus/test'
import {
  AdminConfigVersionDocument,
  AdminListQuery,
  AdminPublishBody,
  AdminRollbackBody,
  AdminVersionParam,
} from './index'

describe('AdminListQuery', () => {
  test('reads a limit from the query string and fills the default', () => {
    expect(AdminListQuery.parse({ limit: '5' })).toEqual({ limit: 5 })
    expect(AdminListQuery.parse({})).toEqual({ limit: 20 })
  })

  test('refuses a limit out of range, not whole, or an unknown key', () => {
    for (const query of [{ limit: '0' }, { limit: '101' }, { limit: '2.5' }, { limit: 'many' }, { cursor: '1' }]) {
      expect(AdminListQuery.safeParse(query).success).toBe(false)
    }
  })

  test('reads before, for the next page, as a whole number from 1', () => {
    expect(AdminListQuery.parse({ limit: '5', before: '12' })).toEqual({ limit: 5, before: 12 })
    for (const before of ['0', '-3', '1.5', 'last']) {
      expect(AdminListQuery.safeParse({ before }).success).toBe(false)
    }
  })
})

describe('AdminVersionParam', () => {
  test('reads a version from 1 out of the path', () => {
    expect(AdminVersionParam.parse({ version: '7' })).toEqual({ version: 7 })
    for (const version of ['0', 'seven', '2.5']) {
      expect(AdminVersionParam.safeParse({ version }).success).toBe(false)
    }
  })
})

describe('AdminConfigVersionDocument', () => {
  test('is a version of the history with its document', () => {
    const version = { version: 2, publishedAt: 5, actor: 'ops@pocketvcr.com', note: null, config: { schema: 1 } }
    expect(AdminConfigVersionDocument.parse(version)).toEqual(version)
    expect(AdminConfigVersionDocument.safeParse({ ...version, config: [] }).success).toBe(false)
  })
})

describe('AdminPublishBody', () => {
  test('takes a document and a trimmed note', () => {
    expect(AdminPublishBody.parse({ config: { schema: 1 }, note: '  why  ' })).toEqual({
      config: { schema: 1 },
      note: 'why',
    })
  })

  test('refuses a document that is not an object, a blank note, or an unknown key', () => {
    for (const body of [{ config: [] }, { config: 'x' }, { config: {}, note: '  ' }, { config: {}, actor: 'me' }]) {
      expect(AdminPublishBody.safeParse(body).success).toBe(false)
    }
  })
})

describe('baseVersion', () => {
  test('is optional, a version, or null or 0 for nothing published', () => {
    for (const baseVersion of [undefined, null, 0, 7]) {
      expect(AdminPublishBody.safeParse({ config: {}, baseVersion }).success).toBe(true)
      expect(AdminRollbackBody.safeParse({ version: 1, baseVersion }).success).toBe(true)
    }
    for (const baseVersion of [-1, 1.5, '7']) {
      expect(AdminPublishBody.safeParse({ config: {}, baseVersion }).success).toBe(false)
    }
  })
})

describe('AdminRollbackBody', () => {
  test('takes a version from 1', () => {
    expect(AdminRollbackBody.parse({ version: 3 })).toEqual({ version: 3 })
    expect(AdminRollbackBody.safeParse({ version: 0 }).success).toBe(false)
    expect(AdminRollbackBody.safeParse({ version: '3' }).success).toBe(false)
  })
})
