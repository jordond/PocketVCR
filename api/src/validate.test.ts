import { env } from 'cloudflare:workers'
import { Hono } from 'hono'
import { describe, expect, test } from 'vitest'
import { z } from 'zod'
import type { AppEnv } from './env'
import { onError } from './middleware/error-handler'
import { jsonBody } from './validate'

const worker = new Hono<AppEnv>()
worker.onError(onError)
worker.post('/', async (c) => c.json(await jsonBody(c, z.object({ a: z.number() }))))

const post = (body: BodyInit) => worker.request('/', { method: 'POST', body }, env)

describe('jsonBody', () => {
  test('reads a body that is JSON', async () => {
    expect(await (await post('{"a":1}')).json()).toEqual({ a: 1 })
  })

  test('answers 400 to a body that is not JSON', async () => {
    const response = await post('{')

    expect(response.status).toBe(400)
    expect(await response.json()).toEqual({ error: { code: 'BAD_REQUEST', message: 'The body is not JSON' } })
  })

  test('answers 400, not 500, to a body that fails while it is read', async () => {
    const failing = new ReadableStream<Uint8Array>({
      pull(controller) {
        controller.error(new Error('the caller went away'))
      },
    })

    const response = await post(failing)

    expect(response.status).toBe(400)
    expect(await response.json()).toEqual({ error: { code: 'BAD_REQUEST', message: 'The body is not JSON' } })
  })
})
