// Tests the cap on experiment keys ever published (ExperimentKeysEverMax): the history's keys read
// in one query, the api's publish and rollback held to them, and the count on GET /v1/admin/config.
// Runs against the local D1 and KV, emptied and migrated before every test (src/test/setup.ts).
import { AdminHeader, ExperimentKeysEverMax } from '@pocketvcr/shared'
import { env, exports } from 'cloudflare:workers'
import { describe, expect, test } from 'vitest'
import { seedVersion } from '../../test/history'
import { D1RemoteConfigHistoryRepo } from './remote-config.history.repo'

const call = (method: string, path: string, body?: unknown) =>
  exports.AdminApi.fetch(
    new Request(`https://api.internal${path}`, {
      method,
      headers: {
        'cf-connecting-ip': '192.0.2.52',
        'content-type': 'application/json',
        [AdminHeader.InternalSecret]: env.INTERNAL_API_SECRET,
        [AdminHeader.Actor]: 'ops@pocketvcr.com',
      },
      ...(body === undefined ? {} : { body: JSON.stringify(body) }),
    }),
  )

const experiment = (key: string) => ({ key, arms: [{ variant: 'a', percent: { min: 0, max: 100 } }] })

/**
 * Writes rows straight to D1 as a history of earlier publishes, each with up to 20 experiments.
 */
async function seed(keys: string[]) {
  for (let at = 0; at < keys.length; at += 20) {
    await seedVersion(
      env.DB,
      { schema: 1, experiments: keys.slice(at, at + 20).map(experiment) },
      { actor: 'cli:me', note: null, createdAt: at + 1 },
    )
  }
}

const keys = (count: number, prefix = 'old') => Array.from({ length: count }, (_, at) => `${prefix}${at}`)

describe('the experiment keys of the history', () => {
  test('are read in one query, distinct, from every row that holds stored experiments', async () => {
    await env.DB.batch(
      [
        JSON.stringify({ schema: 1 }),
        JSON.stringify({ experiments: [] }),
        JSON.stringify({ experiments: [{ key: 'assigned', variant: 'keep' }] }),
        JSON.stringify({ experiments: 'text' }),
        JSON.stringify({ experiments: [5, 'text', experiment('b'), experiment('a')] }),
        JSON.stringify({ experiments: [experiment('a')] }),
        'not json',
      ].map((data) => env.DB.prepare('INSERT INTO remote_config (data) VALUES (?)').bind(data)),
    )

    expect(await new D1RemoteConfigHistoryRepo(env.DB).experimentKeys()).toEqual(['a', 'b'])
  })
})

describe('publishing past the cap on experiment keys ever published', () => {
  test('refuses the 41st distinct key, naming it, the cap and the count so far', async () => {
    await seed(keys(ExperimentKeysEverMax))

    const response = await call('PUT', '/v1/admin/config', { config: { experiments: [experiment('fresh')] } })

    expect(response.status).toBe(400)
    const text = await response.text()
    expect(text).toContain('fresh would be experiment key 41 ever published, past the cap of 40 (40 so far)')
  })

  test('takes keys already in the history at no cost', async () => {
    await seed(keys(ExperimentKeysEverMax))

    const response = await call('PUT', '/v1/admin/config', { config: { experiments: keys(20).map(experiment) } })

    expect(response.status).toBe(200)
  })

  test('allows a rollback to a version whose keys are all counted already', async () => {
    await seed(keys(ExperimentKeysEverMax))

    const response = await call('POST', '/v1/admin/config/rollback', { version: 1 })

    expect(response.status).toBe(200)
  })

  test('counts them on GET /v1/admin/config', async () => {
    await seed(keys(12))

    const body = (await (await call('GET', '/v1/admin/config')).json()) as { experimentKeys: unknown }

    expect(body.experimentKeys).toEqual({ keys: [...keys(12)].sort(), cap: ExperimentKeysEverMax })
  })
})
