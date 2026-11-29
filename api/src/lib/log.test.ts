import { afterEach, describe, expect, test, vi } from 'vitest'
import { logFailure } from './log'

afterEach(() => vi.restoreAllMocks())

describe('logFailure', () => {
  test("logs the message, then the fields, then the error's message, as one object", () => {
    const warn = vi.spyOn(console, 'warn').mockImplementation(() => {})

    logFailure('warn', 'cache write failed', new Error('boom'), { path: '/v1/config' })

    const logged = warn.mock.calls[0]?.[0] as Record<string, unknown>
    expect(logged).toEqual({ message: 'cache write failed', path: '/v1/config', error: 'boom' })
    expect(Object.keys(logged)).toEqual(['message', 'path', 'error'])
  })

  test("takes no field named for the log's own message or error", () => {
    const error = vi.spyOn(console, 'error').mockImplementation(() => {})

    // @ts-expect-error a field may not stand in for the log's own message
    logFailure('error', 'read failed', 'boom', { message: 'other' })
    // @ts-expect-error a field may not stand in for the log's own error
    logFailure('error', 'read failed', 'boom', { error: 'other' })

    expect(error).toHaveBeenCalledTimes(2)
  })
})
