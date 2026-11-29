import { EventErasure, EventLimits, EventsHeader, EventsStored, readEventBatch } from '@pocketvcr/shared'
import { Hono } from 'hono'
import { createMiddleware } from 'hono/factory'
import type { AppEnv } from '../../env'
import { AppError, ErrorCode } from '../../errors'
import { parseJson, parseOr400 } from '../../validate'
import { EventsRepo } from './events.repo'

/**
 * Path of the usage counts. `LIMIT_EVENTS` is charged for this path only.
 */
export const EventsPath = '/v1/events'

/**
 * Sets `EventsHeader` on every answer the path gives: a stored batch, a refusal, a rate limit, an
 * error. The app treats an answer without it as not from this Worker, since a captive portal or a
 * proxy answers 200, 403 and 404 in its name, and none of those may delete what the app has queued.
 * Runs first, before the rate limit, so a 429 carries it too.
 */
export const stampEvents = createMiddleware<AppEnv>(async (c, next) => {
  await next()
  c.res.headers.set(EventsHeader, EventsStored)
})

/**
 * Reads the body as text, or throws a 413 when it is longer than a batch may be. Refuses a declared
 * `Content-Length` over the cap before reading anything. Reads a body without one (chunked) a chunk
 * at a time and refuses it at the first byte past the cap, so it never holds more than the cap.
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
 * `POST /v1/events` and `DELETE /v1/events`: the usage counts. Public and unauthenticated, like
 * `/v1/config`. Only the rate limit reads the caller's IP address, and it is never stored.
 *
 * A batch holds at most 50 events and 64 KB. Its events are judged one by one: an unknown name, an
 * unknown property, a value outside its enum or a device time out of range drops that event, and
 * the rest are stored. Only a body that is not a batch at all gets a 400. The insert is awaited,
 * so `204` means stored.
 *
 * Setting `EVENTS_RETIRED` to `true` answers every batch with `410`, which tells the app to stop
 * sending until its next launch. Erasure still works then.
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
