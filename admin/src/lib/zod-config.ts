import { z } from 'zod'

// zod finds out whether it may compile its parsers by calling `Function('')` once. The page's
// content security policy has no 'unsafe-eval' (public/_headers), so the browser refuses the call
// and reports a violation on every load, though zod then carries on without. Telling it not to
// compile skips the call. Imported first by main.tsx, before any schema parses.
z.config({ jitless: true })
