// Every fixture of contract/remote-config/ that passes the publish check, published whole and then
// fetched from GET /v1/config, comes back as its `.expected.json` document: what the app reads of it
// (docs/api.md, "The contract"). vite.config.ts hands the files in as TEST_FIXTURES.
import { checkForPublish } from '@pocketvcr/shared'
import { env, exports } from 'cloudflare:workers'
import { describe, expect, test } from 'vitest'
import { serviceOf } from './remote-config.routes'

const { TEST_FIXTURES } = env as unknown as { TEST_FIXTURES: Record<string, string> }

const read = (name: string): unknown => JSON.parse(TEST_FIXTURES[name] ?? 'null')

const publishable = Object.keys(TEST_FIXTURES)
  .filter((name) => !name.endsWith('.expected.json') && name !== 'schema.json')
  .filter((name) => checkForPublish(read(name)).ok)
  .sort()

const served = async (): Promise<unknown> =>
  (
    await exports.default.fetch(
      new Request('https://api.pocketvcr.com/v1/config', { headers: { 'cf-connecting-ip': '192.0.2.11' } }),
    )
  ).json()

const expectedDocument = (name: string) =>
  (read(name.replace(/\.json$/, '.expected.json')) as { document: Record<string, unknown> }).document

describe('a contract fixture published and then served', () => {
  // full.json is refused for its experiment assignment, which is the server's to write, not an
  // operator's (the stored `experiments` are the experiments themselves), and nulls.json for its promo with null placements (a promo names at least one). The rest are
  // awkward on purpose and refused for it. full.json is still published below, without its experiments.
  test('the publishable fixtures are found', () => {
    expect(publishable).toEqual(['default.json', 'empty.json'])
  })

  test.each(publishable)('%s comes back as its expected document', async (name) => {
    await serviceOf(env).publish(read(name), { actor: 'test' })

    expect(await served()).toEqual(expectedDocument(name))
  })

  test('full.json without its experiments comes back as its expected document without them', async () => {
    const { experiments: _, ...full } = read('full.json') as Record<string, unknown>
    await serviceOf(env).publish(full, { actor: 'test' })

    expect(await served()).toEqual({ ...expectedDocument('full.json'), experiments: [] })
  })
})
