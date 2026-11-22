import { describe, expect, test } from 'vite-plus/test'
import { AdminListQuery, AdminPublishBody, AdminRollbackBody } from './index'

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
