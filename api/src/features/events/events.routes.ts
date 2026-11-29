import { EventErasure, EventLimits, EventsHeader, EventsStored, readEventBatch } from '@pocketvcr/shared'
import { Hono } from 'hono'
import { createMiddleware } from 'hono/factory'
import type { AppEnv } from '../../env'
import { AppError, ErrorCode } from '../../errors'
import { parseJson, parseOr400 } from '../../validate'
import { EventsRepo } from './events.repo'

/**
 * The path of the usage counts, the only one `LIMIT_EVENTS` is charged for.
 */
export const EventsPath = '/v1/events'

/**
 * Sets `EventsHeader` on every answer the path gives: a stored batch, a refusal, a rate limit, an
 * error. The app counts nothing without it as an answer from this Worker, since a captive portal or
 * a proxy answers 200, 403 and 404 in its name, and none of those may delete what the app has queued.
 * It goes first, before the rate limit, so a 429 carries it too.
 */
export const stampEvents = createMiddleware<AppEnv>(async (c, next) => {
  await next()
  c.res.headers.set(EventsHeader, EventsStored)
})

/**
 * The body as text, or a 413 when it is longer than a batch may be. A declared `Content-Length`
 * over the cap is refused before anything is read. A body with none (chunked) is read a chunk at a
 * time and refused at the first byte past the cap, so no more than the cap is ever held.
 */
async function boundedBody(request: Request): Promise<string> {
  const tooLong = () => new AppError(ErrorCode.PayloadTooLarge, 'The batch is too large', 413)
  if (Number(request.headers.get('content-length') ?? 0) > EventLimits.batchBytes) throw tooLong()
  if (request.body === null) return ''
  const reader = request.body.getReader()
  const chunks: Uint8Array[] = []
  let length = 0
  for (let read = await reader.read(); !read.done; read = await reader.read()) {
    length += read.value.byteLength
    if (length > EventLimits.batchBytes) {
      // A cancel that fails must not turn the 413 into a 500.
      void reader.cancel().catch(() => {})
      throw tooLong()
    }
    chunks.push(read.value)
  }
  const body = new Uint8Array(length)
  let at = 0
  for (const chunk of chunks) {
    body.set(chunk, at)
    at += chunk.byteLength
  }
  return new TextDecoder().decode(body)
}

/**
 * `POST /v1/events` and `DELETE /v1/events`: the usage counts (docs/api.md, "Usage counts"). Public
 * and unauthenticated, as `/v1/config` is. The caller's IP address is read by the rate limit and
 * nowhere else, and is never stored.
 *
 * A batch is at most 50 events and 64 KB. Its events are judged one by one: an unknown name, an
 * unknown property, a value outside its enum or a device time out of range drops that event, and
 * the rest are stored. Only a body that is not a batch at all is a 400. The insert is awaited, so
 * `204` means stored.
 *
 * `EVENTS_RETIRED` set to `true` answers every batch with `410`, which the app reads as the order
 * to stop sending until its next launch. Erasure still works then.
 */
export const eventsRoutes = new Hono<AppEnv>()
  .post('/', async (c) => {
    if (c.env.EVENTS_RETIRED === 'true') {
      throw new AppError(ErrorCode.Gone, 'Usage counts are no longer collected', 410)
    }
    const now = Date.now()
    const read = readEventBatch(parseJson(await boundedBody(c.req.raw)), now)
    if (read === null) throw new AppError(ErrorCode.BadRequest, 'The body is not a batch of events', 400)
    await new EventsRepo(c.env.ANALYTICS).store(read.batch, read.events, now)
    return c.body(null, 204)
  })
  .delete('/', async (c) => {
    const { install } = parseOr400(EventErasure, parseJson(await boundedBody(c.req.raw)))
    await new EventsRepo(c.env.ANALYTICS).erase(install)
    return c.body(null, 204)
  })
