import { AdminErrorBody, AdminMe, AdminStoredConfig } from '@pocketvcr/shared'
import type { z } from 'zod'

/**
 * The dashboard's calls, to its own Worker's `/api/*`, which proxies them to the api's
 * `/v1/admin/*` (docs/admin.md). Every answer is read against its shape from `@pocketvcr/shared`,
 * so a caller gets a typed value or an [ApiError] whose message can be shown as it is.
 */
const Base = '/api'

/** A call that failed. [code] is the api's error code, or one of this client's own. */
export class ApiError extends Error {
  constructor(
    readonly status: number,
    readonly code: string,
    message: string,
  ) {
    super(message)
    this.name = 'ApiError'
  }
}

/** The codes this client gives when the api gave none. */
export const ClientErrorCode = {
  /** The request did not get an answer, which is also what an Access sign-in redirect looks like. */
  Network: 'NETWORK',
  /** An error status with a body not in the api's shape. */
  Http: 'HTTP_ERROR',
  /** A success whose body is not in the shape expected. */
  Unexpected: 'UNEXPECTED_RESPONSE',
} as const

async function request<T>(path: string, schema: z.ZodType<T>, init: RequestInit = {}): Promise<T> {
  const headers = new Headers(init.headers)
  if (init.body != null && !headers.has('content-type')) headers.set('content-type', 'application/json')
  let response: Response
  try {
    response = await fetch(`${Base}${path}`, { credentials: 'same-origin', ...init, headers })
  } catch {
    throw new ApiError(
      0,
      ClientErrorCode.Network,
      'The dashboard could not reach its server. If your session has ended, reload the page to sign in again.',
    )
  }
  const body: unknown = await response.json().catch(() => undefined)
  if (!response.ok) {
    const error = AdminErrorBody.safeParse(body)
    if (error.success) throw new ApiError(response.status, error.data.error.code, error.data.error.message)
    throw new ApiError(response.status, ClientErrorCode.Http, `The request failed with status ${response.status}.`)
  }
  const parsed = schema.safeParse(body)
  if (!parsed.success) {
    throw new ApiError(
      response.status,
      ClientErrorCode.Unexpected,
      'The answer was not in the shape the dashboard reads.',
    )
  }
  return parsed.data
}

/** Who is signed in, answered by the dashboard's Worker from the Access session. */
export const getMe = () => request('/me', AdminMe)

/** The stored store display config: D1's newest version, with when, who and why. */
export const getStoredConfig = () => request('/config', AdminStoredConfig)
