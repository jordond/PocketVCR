import { cleanup, fireEvent, screen, within } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, test, vi } from 'vitest'
import { FakeApi, renderEditor } from '../../test/fake-api'
import { Simulator } from './Simulator'

/**
 * Loads the stored-config contract's targeted document and its first case.
 */
const fixtures = import.meta.glob<unknown>('../../../../contract/stored-config/targeted*.json', {
  import: 'default',
  eager: true,
})
const fixture = (name: string): unknown => Object.entries(fixtures).find(([path]) => path.endsWith(`/${name}`))?.[1]
const targeted = fixture('targeted.json') as Record<string, unknown>
type Case = { facts: Record<string, unknown>; at: string; matched: string[] }
const first = (fixture('targeted.cases.json') as Case[])[0] as Case

beforeEach(() => {
  sessionStorage.clear()
  // Fakes only the clock, set to the case's time, so the holidays condition is
  // evaluated as in the contract.
  vi.useFakeTimers({ toFake: ['Date'] })
  vi.setSystemTime(new Date(first.at))
})

afterEach(() => {
  cleanup()
  vi.useRealTimers()
  vi.unstubAllGlobals()
})

const change = (label: string, value: string) => fireEvent.change(screen.getByLabelText(label), { target: { value } })

describe('the simulator', () => {
  test("shows what an install of the contract's first case is served: its conditions, its arm, its placements", async () => {
    renderEditor(new FakeApi(targeted), <Simulator />)

    // The draft is read before the experiments show: wait for them, not for the panel.
    await screen.findByRole('table', { name: /Each experiment's bucket and arm/ })
    change('Platform', String(first.facts.platform))
    change('App version', String(first.facts.version))
    change('Membership', String(first.facts.member))
    change('Language', String(first.facts.locale))
    change('Install id', String(first.facts.install))

    const matched = screen.getByRole('heading', { name: 'Conditions that matched' }).closest('section') as HTMLElement
    expect(
      within(matched)
        .getAllByRole('listitem')
        .map((each) => each.textContent),
    ).toEqual(first.matched)
    const arms = screen.getByRole('table', { name: /Each experiment's bucket and arm/ })
    expect(within(arms).getByRole('row', { name: /flyer_after_tap/ }).textContent).toBe('flyer_after_tap92keep')
    expect(within(arms).getByRole('row', { name: /paused/ }).textContent).toContain('The experiment is off')
    const shows = screen.getByRole('table', { name: 'What each placement shows this install' })
    expect(within(shows).getByRole('row', { name: /Flyer on the shelf/ }).textContent).toContain('horror-launch')
    expect(screen.getByLabelText('The served config, as JSON').textContent).toContain('"keepAfterTap": true')
  })

  test('puts an install with no id in no experiment, and spreads random ids across the arms', async () => {
    renderEditor(new FakeApi(targeted), <Simulator />)

    // The draft is read before the experiments show: wait for them, not for the panel.
    await screen.findByRole('table', { name: /Each experiment's bucket and arm/ })
    const arms = screen.getByRole('table', { name: /Each experiment's bucket and arm/ })
    expect(within(arms).getByRole('row', { name: /flyer_after_tap/ }).textContent).toContain('No install id was sent')

    fireEvent.click(screen.getByRole('button', { name: 'Spread' }))
    const spread = await screen.findByRole('table', { name: /1,000 install ids in flyer_after_tap/ })
    const count = (variant: string) =>
      Number(
        within(spread)
          .getByRole('row', { name: new RegExp(`^${variant}`) })
          .children[1]?.textContent?.replace(',', ''),
      )
    expect(count('put_away') + count('keep')).toBe(1000)
    expect(count('put_away')).toBeGreaterThan(420)
    expect(count('put_away')).toBeLessThan(580)
  })

  test('reads out a one-line summary, and judges "Now" at the time of each change', async () => {
    renderEditor(new FakeApi(targeted), <Simulator />)

    await screen.findByRole('table', { name: /Each experiment's bucket and arm/ })
    change('Install id', String(first.facts.install))
    expect(screen.getByRole('status').textContent).toBe('Matched guests. flyer_after_tap: keep; paused: no arm.')

    // The holidays begin while the panel is open, so the next change is evaluated at the new time.
    vi.setSystemTime(new Date('2026-12-24T09:00:00Z'))
    change('Language', 'fr-CA')
    expect(screen.getByRole('status').textContent).toBe(
      'Matched guests, holidays. flyer_after_tap: keep; paused: no arm.',
    )
  })

  test('runs the published version or the draft', async () => {
    renderEditor(new FakeApi(targeted), <Simulator />)

    fireEvent.click(await screen.findByRole('radio', { name: /The published version/ }))
    expect(await screen.findByText('v1, as stored.')).toBeTruthy()
    expect(screen.getByRole('table', { name: /Each experiment's bucket and arm/ })).toBeTruthy()
  })
})
