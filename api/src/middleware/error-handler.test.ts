import { env } from 'cloudflare:workers'
import { Hono } from 'hono'
import { HTTPException } from 'hono/http-exception'
import { afterEach, describe, expect, test, vi } from 'vitest'
import type { AppEnv } from '../env'
import { AppError, ErrorCode } from '../errors'
import { app } from '../index'
import { notFound, onError } from './error-handler'

const SECRET = 'connection string postgres://user:hunter2@db'

afterEach(() => {
  vi.restoreAllMocks()
})

// A Worker of its own with the api's handlers, so a route can throw on purpose.
const throwing = (error: Error): Hono<AppEnv> => {
  const worker = new Hono<AppEnv>()
  worker.onError(onError)
  worker.notFound(notFound)
  worker.get('/throws', () => {
    throw error
  })
  return worker
}

describe('onError', () => {
  test('answers an unexpected error with a bare 500, no message and no stack', async () => {
    const log = vi.spyOn(console, 'error').mockImplementation(() => {})

    const response = await throwing(new Error(SECRET)).request('/throws', {}, env)
    const body = await response.text()

    expect(response.status).toBe(500)
    expect(JSON.parse(body)).toEqual({ error: { code: 'INTERNAL', message: 'Internal error' } })
    expect(body).not.toContain('hunter2')
    expect(body).not.toContain('error-handler.test')
    expect(log).toHaveBeenCalledOnce()
  })

  test('logs what it does not send', async () => {
    const log = vi.spyOn(console, 'error').mockImplementation(() => {})

    await throwing(new Error(SECRET)).request('/throws', {}, env)

    expect(log).toHaveBeenCalledWith(
      expect.objectContaining({ path: '/throws', error: SECRET, stack: expect.stringContaining('Error') }),
    )
  })

  test('answers an AppError with its own status, code and message', async () => {
    const response = await throwing(new AppError(ErrorCode.NotFound, 'No such tape', 404)).request('/throws', {}, env)

    expect(response.status).toBe(404)
    expect(await response.json()).toEqual({ error: { code: 'NOT_FOUND', message: 'No such tape' } })
  })

  test('answers a 4xx HTTPException with its own status and message in the error shape', async () => {
    const response = await throwing(new HTTPException(400, { message: 'Malformed JSON in request body' })).request(
      '/throws',
      {},
      env,
    )
    const body = await response.text()

    expect(response.status).toBe(400)
    expect(response.headers.get('content-type')).toMatch(/^application\/json/)
    expect(JSON.parse(body)).toEqual({ error: { code: 'BAD_REQUEST', message: 'Malformed JSON in request body' } })
    expect(body).not.toContain('error-handler.test')
  })

  test('gives a 4xx HTTPException the code for its status', async () => {
    const response = await throwing(new HTTPException(429, { message: 'Slow down' })).request('/throws', {}, env)

    expect(response.status).toBe(429)
    expect(await response.json()).toEqual({ error: { code: 'RATE_LIMITED', message: 'Slow down' } })
  })

  test('answers a 5xx HTTPException with its status and no message', async () => {
    const log = vi.spyOn(console, 'error').mockImplementation(() => {})

    const response = await throwing(new HTTPException(503, { message: SECRET })).request('/throws', {}, env)
    const body = await response.text()

    expect(response.status).toBe(503)
    expect(JSON.parse(body)).toEqual({ error: { code: 'INTERNAL', message: 'Internal error' } })
    expect(body).not.toContain('hunter2')
    expect(log).toHaveBeenCalledOnce()
  })

  test('is the api’s handler', async () => {
    const response = await app.request('/nothing-here', {}, env)

    expect(response.status).toBe(404)
    expect(await response.json()).toEqual({ error: { code: 'NOT_FOUND', message: 'Not found' } })
  })
})
