import { RemoteConfig } from '@pocketvcr/shared'
import { afterEach, expect, test, vi } from 'vitest'
import { z } from 'zod'
import './zod-config'

afterEach(() => vi.restoreAllMocks())

test('zod is told not to compile its parsers, which the content security policy would refuse', () => {
  expect(z.config().jitless).toBe(true)
})

test("parsing a document never calls Function, in the page's zod or the shared package's", () => {
  const called = vi.spyOn(globalThis, 'Function')
  expect(RemoteConfig.safeParse({ schema: 1 }).success).toBe(true)
  expect(z.object({ a: z.string() }).safeParse({ a: 'b' }).success).toBe(true)
  expect(called).not.toHaveBeenCalled()
})
