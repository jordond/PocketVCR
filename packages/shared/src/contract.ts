import { z } from 'zod'
import { DefaultRemoteConfig, RemoteConfig } from './remote-config'

/**
 * Names the two files in `contract/remote-config/` that are generated from the schema, not
 * written by hand. `kit config fixtures` writes them. `contract.test.ts` fails when the
 * committed ones differ.
 */
export const GeneratedFixtures = {
  'default.json': () => json(DefaultRemoteConfig),
  'schema.json': () => json(z.toJSONSchema(RemoteConfig, { io: 'input', target: 'draft-2020-12' })),
} as const satisfies Record<string, () => string>

/**
 * Fixtures directory, relative to the repo root.
 */
export const FixturesDirectory = 'contract/remote-config'

function json(value: unknown): string {
  return `${JSON.stringify(value, null, 2)}\n`
}

/**
 * Stored-document fixtures directory (`contract/stored-config/`), relative to the repo root. Each
 * `<name>.json` is a document an operator could publish. `<name>.cases.json` beside it lists the
 * requests to resolve it for and what each must be served. The shared package and the Worker test
 * them. The app never sees a stored document, so it does not.
 */
export const StoredFixturesDirectory = 'contract/stored-config'

/**
 * Usage-count fixtures directory, relative to the repo root.
 */
export const AnalyticsFixturesDirectory = 'contract/analytics'
