const errorMessage = (err: unknown): string => (err instanceof Error ? err.message : String(err))

/**
 * Logs a failure the api carries on past. An object, not a formatted string, so Workers Logs indexes
 * the fields: `message`, then `fields`, then `error` with `err`'s message. Never put a request's
 * facts, an install or analytics ID, or an API key into `fields`.
 */
export function logFailure(
  level: 'warn' | 'error',
  message: string,
  err: unknown,
  fields: Record<string, unknown> & { message?: never; error?: never } = {},
): void {
  console[level]({ message, ...fields, error: errorMessage(err) })
}
