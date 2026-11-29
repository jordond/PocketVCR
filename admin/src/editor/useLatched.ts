import { useState } from 'react'

/**
 * Computes a value once for `identity` and keeps it until the identity changes. A form uses it for
 * "this entry is published, so its id is fixed": decided when the entry is selected, not from the
 * text being typed. A new entry whose id passes through a published id while being typed therefore
 * does not lock mid-word. Recomputes during render when `identity` changes, React's pattern for
 * state that follows a prop.
 */
export function useLatched<T>(identity: string, compute: () => T): T {
  const [latched, setLatched] = useState(() => ({ identity, value: compute() }))
  if (latched.identity === identity) return latched.value
  const next = { identity, value: compute() }
  setLatched(next)
  return next.value
}
