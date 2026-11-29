// `kit config set` and `rollback` against fake stores that record every call: a remote write is
// confirmed before the D1 append and before either KV put, and a refusal or a cancel writes nothing.
import { describe, expect, test } from 'bun:test'
import { ExitCode } from '@jordond/kit'
import type { ActionStores, Ctx, Shared } from '../commands/config'
import { rollbackConfig, setConfig } from '../commands/config'
import * as shared from '../../packages/shared/src/index'
import { failure, fakePrompt } from './fakes'

const v1 = {
  schema: 1,
  store: { placements: {}, promos: [], featured: ['card'] },
  conditions: [],
  overrides: {},
  experiments: [],
}
const v2 = { ...v1, store: { ...v1.store, featured: [] } }

/**
 * Two published versions, v2 the newest. Every call is pushed onto `heard`.
 */
function fakeStores(remote: boolean, heard: string[]): ActionStores {
  const rows = [v1, v2].map((data, at) => ({
    version: at + 1,
    data: JSON.stringify(data),
    actor: 'cli:test',
    note: null,
    created_at: 1_700_000_000_000 + at,
  }))
  return {
    remote,
    where: remote ? 'remote' : 'local',
    experimentKeys: () => {
      heard.push('read keys')
      return Promise.resolve([])
    },
    latest: () => {
      heard.push('read latest')
      return Promise.resolve(rows.at(-1))
    },
    at: (version) => {
      heard.push(`read v${version}`)
      return Promise.resolve(rows.find((row) => row.version === version))
    },
    appendIfNewest: (_document, _by, { base }) => {
      heard.push('append')
      return Promise.resolve(base + 1)
    },
    put: (_document, { version }) => {
      heard.push(`put v${version}`)
      return Promise.resolve()
    },
  }
}

function fakeCtx(interactive: boolean, yes = false): Ctx {
  const quiet = () => true
  return {
    flags: { json: false, dryRun: false, yes, verbose: false, quiet: false, bail: false, interactive, ci: false },
    log: { info: quiet, step: quiet, success: quiet, warn: quiet, error: () => {}, dim: quiet },
  } as unknown as Ctx
}

const writes = (heard: string[]) => heard.filter((call) => call === 'append' || call.startsWith('put'))

const actions = [
  { name: 'set', run: setConfig, argument: '{"store":{"featured":["card"]}}' },
  { name: 'rollback', run: rollbackConfig, argument: '1' },
] as const

describe.each(actions)('kit config $name --remote', ({ name, run, argument }) => {
  test('with no terminal, refuses before any write, --yes or not', async () => {
    for (const yes of [false, true]) {
      const heard: string[] = []
      const { prompt } = fakePrompt('publish', heard)
      const err = await failure(
        run(fakeCtx(false, yes), fakeStores(true, heard), shared as Shared, argument, null, { prompt, show: () => {} }),
      )
      expect(err.exitCode).toBe(ExitCode.usage)
      expect(heard).not.toContain('confirm')
      expect(writes(heard)).toEqual([])
    }
  })

  test('cancelled at the prompt, writes nothing', async () => {
    const heard: string[] = []
    const { prompt } = fakePrompt(null, heard)
    const err = await failure(
      run(fakeCtx(true), fakeStores(true, heard), shared as Shared, argument, null, { prompt, show: () => {} }),
    )
    expect(err.exitCode).toBe(ExitCode.interrupted)
    expect(writes(heard)).toEqual([])
  })

  test('answered with anything but the word, writes nothing', async () => {
    const heard: string[] = []
    const { prompt } = fakePrompt('yes', heard)
    const err = await failure(
      run(fakeCtx(true), fakeStores(true, heard), shared as Shared, argument, null, { prompt, show: () => {} }),
    )
    expect(err.message).toBe('not confirmed, so nothing was written')
    expect(writes(heard)).toEqual([])
  })

  test('confirmed, shows the change against the live version, then appends and puts', async () => {
    const heard: string[] = []
    const shown: string[] = []
    const { prompt } = fakePrompt('publish', heard)
    await run(fakeCtx(true), fakeStores(true, heard), shared as Shared, argument, null, {
      prompt,
      show: (line) => shown.push(line),
    })
    const confirmed = heard.indexOf('confirm')
    expect(confirmed).toBeGreaterThanOrEqual(0)
    expect(heard.slice(confirmed + 1).filter((call) => writes([call]).length > 0)).toEqual(['append', 'put v3'])
    expect(writes(heard.slice(0, confirmed))).toEqual([])
    expect(shown).toContain('Changes from v2, the version live now:')
    expect(shown.some((line) => line.startsWith('+ '))).toBe(true)
    if (name === 'rollback') expect(shown.some((line) => line.startsWith('Restoring v1 '))).toBe(true)
  })
})

test('the local stores are written without a prompt', async () => {
  const heard: string[] = []
  const { prompt } = fakePrompt(null, heard)
  await setConfig(fakeCtx(false), fakeStores(false, heard), shared as Shared, '{}', null, { prompt })
  expect(heard).not.toContain('confirm')
  expect(writes(heard)).toEqual(['append', 'put v3'])
})
