import { cleanup, screen, waitFor, within } from '@testing-library/react'
import type { ReactNode } from 'react'
import { afterEach, beforeEach, describe, expect, test, vi } from 'vitest'
import { draftProblems } from '../lib/draft'
import { FakeApi, promo, renderEditor } from '../test/fake-api'
import { Conditions } from './Conditions'
import { Experiments } from './Experiments'
import { Placements } from './Placements'

/**
 * The guard on the forms of conditions, overrides and experiments: every problem the shared publish
 * check finds in a draft is shown on the screen that edits it, at a field or listed with its path,
 * never only in the bar. Each draft below is built to make the check name as many paths as it can.
 */

beforeEach(() => sessionStorage.clear())

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
})

const guests = { id: 'guests', label: 'Guests', criteria: { member: false } }
const published = { conditions: [guests], store: { promos: [promo('a')] } }

/** [screen] over a published version, with [draft] kept for a reload over it, as the editor reads it. */
function renderDraft(draft: Record<string, unknown>, page: ReactNode) {
  const api = new FakeApi(published)
  const base = api.newest?.config ?? {}
  sessionStorage.setItem(
    'pocketvcr-admin-draft',
    JSON.stringify({ baseVersion: 1, base, draft: { ...base, ...draft } }),
  )
  renderEditor(api, page)
  return { ...base, ...draft }
}

const occurrences = (text: string, message: string): number => text.split(message).length - 1

/** Every problem of [draft] under [section] is written on the page titled [title], as many times as it is found. */
async function expectEveryProblemShown(draft: Record<string, unknown>, title: string, section: string) {
  const problems = draftProblems(draft).filter(({ path }) => path === section || path.startsWith(`${section}.`))
  expect(problems.length).toBeGreaterThan(0)
  const page = (await screen.findByRole('heading', { level: 1, name: title })).parentElement as HTMLElement
  const counts = new Map<string, number>()
  for (const { message } of problems) counts.set(message, (counts.get(message) ?? 0) + 1)
  await waitFor(() => {
    const text = page.textContent ?? ''
    const missing = [...counts].filter(([message, count]) => occurrences(text, message) < count)
    expect(missing.map(([message]) => problems.find((each) => each.message === message)?.path)).toEqual([])
  })
  return problems.map(({ path }) => path)
}

const pathsOf = (draft: Record<string, unknown>) => draftProblems(draft).map(({ path }) => path)

describe('every problem of a condition is shown on the conditions screen', () => {
  const cases: [string, Record<string, unknown>][] = [
    [
      'each field wrong',
      {
        id: 'Bad Id',
        label: '',
        description: 'x'.repeat(300),
        extra: 1,
        criteria: {
          platforms: ['windows', 'ios'],
          minVersion: 'x',
          maxVersion: '1.y',
          minBuild: -1,
          maxBuild: 'z',
          member: 'yes',
          locales: ['en', '!!'],
          percent: { min: 150, max: 'a', seed: '' },
          from: 'nope',
          to: 'nope',
          installs: ['a', ''],
        },
      },
    ],
    [
      'the fields at odds',
      {
        id: 'b',
        label: 'B',
        criteria: {
          platforms: ['android', 'ios'],
          minBuild: 5,
          maxBuild: 2,
          minVersion: '2',
          maxVersion: '1',
          percent: { min: 60, max: 10 },
          from: '2027-01-02T00:00:00Z',
          to: '2027-01-01T00:00:00Z',
        },
      },
    ],
    [
      'a criterion this release does not know',
      { id: 'c', label: 'C', criteria: { soon: true, installs: Array.from({ length: 21 }, (_, at) => `i${at}`) } },
    ],
    ['a slice that is not an object', { id: 'd', label: 'D', criteria: { percent: 'half' } }],
    ['criteria that are not an object', { id: 'f', label: 'F', criteria: 'all' }],
    ['an entry that is not a condition', 42 as unknown as Record<string, unknown>],
  ]

  test.each(cases)('%s', async (_, condition) => {
    const draft = renderDraft({ conditions: [condition] }, <Conditions />)
    await expectEveryProblemShown(draft, 'Conditions', 'conditions')
  })

  test('the cases reach the paths a field shows only under it', () => {
    const paths = cases.flatMap(([, condition]) => pathsOf({ ...published, conditions: [condition] }))

    expect(paths).toEqual(
      expect.arrayContaining([
        'conditions.0.criteria.locales.1',
        'conditions.0.criteria.platforms.0',
        'conditions.0.criteria.installs.1',
        'conditions.0.criteria.percent',
        'conditions.0',
      ]),
    )
  })
})

describe('every problem of an experiment is shown on the experiments screen', () => {
  const arm = (variant: string, min: number, max: number, fields: Record<string, unknown> = {}) => ({
    variant,
    percent: { min, max },
    ...fields,
  })
  const cases: [string, unknown[]][] = [
    [
      'each field wrong',
      [
        {
          key: 'Bad Key',
          enabled: 'yes',
          conditionIds: ['nope', 'guests'],
          extra: 1,
          arms: [
            arm('Bad', 50, 10, {
              extra: 1,
              overrides: { 'store.placements.nope.enabled': true, 'store.placements.shelf_flyer.enabled': 'x' },
              promos: { ghost: { tag: 'new' }, a: { tag: 'bogus', id: 'x' } },
            }),
            arm('b', 20, 100),
          ],
        },
      ],
    ],
    ['an arm that empties a promo', [{ key: 'e', arms: [arm('a', 0, 100, { promos: { a: { placements: [] } } })] }]],
    ['no arms', [{ key: 'b', arms: [] }]],
    ['an assignment in place of an experiment', [{ key: 'c', variant: 'x' }]],
    [
      'parts that are not what they should be',
      [{ key: 'd', conditionIds: 'x', arms: [{ variant: 'a', percent: 'all', overrides: 'x', promos: 'y' }] }],
    ],
    ['an entry that is not an experiment', [42]],
    [
      'more than a document holds',
      Array.from({ length: 21 }, (_, at) => ({ key: `k${at}`, arms: [arm('a', 0, 100)] })),
    ],
  ]

  test.each(cases)('%s', async (_, experiments) => {
    const draft = renderDraft({ experiments }, <Experiments />)
    await expectEveryProblemShown(draft, 'Experiments', 'experiments')
  })

  test('the cases reach the paths a field shows only under it', () => {
    const paths = cases.flatMap(([, experiments]) => pathsOf({ ...published, experiments }))

    expect(paths).toEqual(
      expect.arrayContaining([
        'experiments',
        'experiments.0',
        'experiments.0.arms',
        'experiments.0.arms.0.promos.a.placements',
      ]),
    )
  })
})

describe('every problem of the overrides is shown on the placements screen', () => {
  test('a path that is not a leaf, a condition that is not one, a value a leaf does not take', async () => {
    const overrides = {
      'store.placements.nope.enabled': { guests: true },
      'store.placements.shelf_flyer.enabled': { ghost: 'x', guests: 'y' },
    }
    const draft = renderDraft({ overrides }, <Placements />)
    const paths = await expectEveryProblemShown(draft, 'Placements', 'overrides')

    expect(paths).toEqual(
      expect.arrayContaining([
        'overrides.store.placements.nope.enabled.guests',
        'overrides.store.placements.shelf_flyer.enabled.ghost',
        'overrides.store.placements.shelf_flyer.enabled.guests',
      ]),
    )
  })

  test('a leaf that is not an object of values', async () => {
    const draft = renderDraft({ overrides: { 'store.placements.store_top.enabled': 'off' } }, <Placements />)
    await expectEveryProblemShown(draft, 'Placements', 'overrides')
  })

  test("tie a leaf value's problem to its control", async () => {
    renderDraft({ overrides: { 'store.placements.shelf_flyer.enabled': { guests: 'y' } } }, <Placements />)

    const control = await screen.findByLabelText('Shown for Guests')
    expect(control.getAttribute('aria-invalid')).toBe('true')
    const described = (control.getAttribute('aria-describedby') ?? '').split(' ')
    expect(described.map((id) => document.getElementById(id)?.textContent ?? '').join(' ')).toContain(
      'takes true or false',
    )
  })
})

describe("an arm's leaf value", () => {
  test('has its problem tied to its control', async () => {
    renderDraft(
      {
        experiments: [
          {
            key: 'k',
            arms: [
              {
                variant: 'a',
                percent: { min: 0, max: 100 },
                overrides: { 'store.placements.shelf_flyer.enabled': 'x' },
              },
            ],
          },
        ],
      },
      <Experiments />,
    )

    const arm = await screen.findByRole('region', { name: 'Arm 1: a' })
    const control = within(arm).getByLabelText('Value')
    expect(control.getAttribute('aria-invalid')).toBe('true')
  })
})
