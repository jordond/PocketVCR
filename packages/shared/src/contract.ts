import { z } from 'zod'
import { DefaultRemoteConfig, RemoteConfig } from './remote-config'

/**
 * The two files of `contract/remote-config/` written from the schema rather than by hand.
 * `kit config fixtures` writes them; `contract.test.ts` fails when the committed ones differ.
 */
export const GeneratedFixtures = {
  'default.json': () => json(DefaultRemoteConfig),
  'schema.json': () => json(z.toJSONSchema(RemoteConfig, { io: 'input', target: 'draft-2020-12' })),
} as const satisfies Record<string, () => string>

/** The directory of the fixtures, from the repo root. */
export const FixturesDirectory = 'contract/remote-config'

function json(value: unknown): string {
  return `${JSON.stringify(value, null, 2)}\n`
}
