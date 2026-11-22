import { useState } from 'react'

/**
 * A value worked out once for [identity] and kept until the identity changes: a form's "this entry is
 * published, so its id is fixed", decided when the entry is selected and not from the text being
 * typed into it, so a new entry typed through a published id on the way to another does not lock
 * mid-word. Recomputed during render when [identity] changes, React's pattern for state that follows a
 * prop.
 */
export function useLatched<T>(identity: string, compute: () => T): T {
  const [latched, setLatched] = useState(() => ({ identity, value: compute() }))
  if (latched.identity === identity) return latched.value
  const next = { identity, value: compute() }
  setLatched(next)
  return next.value
}
