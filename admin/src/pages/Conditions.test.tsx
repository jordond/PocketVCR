import { cleanup, fireEvent, screen, within } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, test, vi } from 'vitest'
import { FakeApi, promo, renderEditor, savedDraft } from '../test/fake-api'
import { Conditions } from './Conditions'

beforeEach(() => sessionStorage.clear())

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
})

/**
 * Returns the error tied to `control` by `aria-describedby`, or null.
 */
function errorOf(control: HTMLElement): string | null {
  const ids = control.getAttribute('aria-describedby')?.split(' ') ?? []
  const text = ids.map((id) => document.getElementById(id)?.textContent ?? '').find((each) => each.startsWith('✖'))
  return text === undefined ? null : text.replace(/^✖\s*/, '')
}

const saved = savedDraft

const review = () => screen.getByRole('button', { name: 'Review' }) as HTMLButtonElement

const guests = { id: 'guests', label: 'Guests', criteria: { member: false } }
const ios = { id: 'ios', label: 'iOS', criteria: { platforms: ['ios'] } }

describe('the conditions screen', () => {
  test('with none, says what a condition is, and a new one matches everyone', async () => {
    renderEditor(new FakeApi({}), <Conditions />)

    expect(await screen.findByRole('heading', { name: 'No conditions yet' })).toBeTruthy()
    fireEvent.click(screen.getByRole('button', { name: 'New condition' }))

    expect(await screen.findByRole('heading', { name: 'new-condition' })).toBeTruthy()
    expect(screen.getByText('No criteria: it matches everyone.')).toBeTruthy()
    expect(review().disabled).toBe(false)
  })

  test("says each criterion in words, and shows the check's problem at its field", async () => {
    renderEditor(new FakeApi({ conditions: [ios] }), <Conditions />)

    expect(await screen.findByText('On iOS.')).toBeTruthy()
    const version = screen.getByLabelText('From version')
    fireEvent.change(version, { target: { value: '1.x' } })
    expect(errorOf(version)).toBe('a version, such as 1.2 or 1.10.3')
    expect(review().disabled).toBe(true)
    fireEvent.change(version, { target: { value: '1.2' } })
    expect(errorOf(version)).toBeNull()
    expect(screen.getByText('App version 1.2 or later.')).toBeTruthy()

    const build = screen.getByLabelText('From build') as HTMLInputElement
    expect(build.disabled).toBe(false)
    fireEvent.click(screen.getByRole('checkbox', { name: 'Android' }))
    expect((screen.getByLabelText('From build') as HTMLInputElement).disabled).toBe(true)
    fireEvent.click(screen.getByRole('checkbox', { name: 'Android' }))
    fireEvent.change(screen.getByLabelText('From build'), { target: { value: '40' } })
    fireEvent.click(screen.getByRole('checkbox', { name: 'Android' }))
    expect(errorOf(screen.getByLabelText('From build'))).toBe(
      'a build bound names exactly one platform: android and ios number their builds apart',
    )
    expect(saved()?.conditions).toEqual([
      { ...ios, criteria: { platforms: ['android', 'ios'], minVersion: '1.2', minBuild: 40 } },
    ])
  })

  test('takes languages a line each, and draws the slice of installs', async () => {
    renderEditor(new FakeApi({ conditions: [guests] }), <Conditions />)

    fireEvent.change(await screen.findByLabelText('Languages'), { target: { value: 'en\nfr-CA\n' } })
    fireEvent.click(screen.getByRole('checkbox', { name: /Only a slice of installs/ }))
    fireEvent.change(screen.getByLabelText('Below bucket'), { target: { value: '10' } })

    expect(saved()?.conditions).toEqual([
      { ...guests, criteria: { member: false, locales: ['en', 'fr-CA'], percent: { min: 0, max: 10 } } },
    ])
    expect(screen.getByRole('img', { name: /The slice of the 100 buckets: In the slice, buckets 0 to 9/ })).toBeTruthy()
    expect((screen.getByLabelText('Languages') as HTMLTextAreaElement).value).toBe('en\nfr-CA\n')
  })

  test("keeps a new condition's id open while it is typed through a published one", async () => {
    renderEditor(new FakeApi({ conditions: [guests] }), <Conditions />)

    fireEvent.click(await screen.findByRole('button', { name: 'New condition' }))
    await screen.findByRole('heading', { name: 'new-condition' })
    for (const text of ['g', 'guests', 'guests-2'])
      fireEvent.change(screen.getByLabelText('Id'), { target: { value: text } })

    expect(screen.getByLabelText('Id').hasAttribute('readonly')).toBe(false)
    expect((saved()?.conditions as { id: string }[]).map(({ id }) => id)).toEqual(['guests', 'guests-2'])
  })

  test('decides again whether an id is fixed after a discard puts a published, used condition back', async () => {
    const api = new FakeApi({
      conditions: [ios, guests],
      store: { promos: [promo('a', { conditionIds: ['guests'] })] },
    })
    renderEditor(api, <Conditions />)
    const base = api.newest?.config as Record<string, unknown>

    // In the JSON tab, removes guests and the promo's use of it, and puts a new
    // condition in its place.
    fireEvent.click(await screen.findByRole('tab', { name: 'JSON' }))
    const replaced = {
      ...base,
      conditions: [ios, { id: 'new-one', label: 'New', criteria: {} }],
      store: { ...(base.store as object), promos: [promo('a')] },
    }
    fireEvent.change(screen.getByLabelText('The draft, as JSON'), { target: { value: JSON.stringify(replaced) } })
    fireEvent.click(screen.getByRole('button', { name: 'Apply to the draft' }))
    fireEvent.click(screen.getByRole('tab', { name: 'Conditions' }))
    fireEvent.click(
      within(await screen.findByRole('list', { name: 'Conditions, first match first' })).getByText('new-one'),
    )
    expect(await screen.findByRole('heading', { name: 'new-one' })).toBeTruthy()
    expect(screen.getByLabelText('Id').hasAttribute('readonly')).toBe(false)

    fireEvent.click(screen.getByRole('button', { name: 'Discard' }))
    fireEvent.click(
      within(await screen.findByRole('dialog', { name: 'Discard every change?' })).getByRole('button', {
        name: 'Discard',
      }),
    )

    expect(await screen.findByRole('heading', { name: 'guests' })).toBeTruthy()
    expect(screen.getByLabelText('Id').hasAttribute('readonly')).toBe(true)
  })

  test('lists where a condition is used, and refuses to delete it until nothing names it', async () => {
    renderEditor(
      new FakeApi({
        conditions: [guests],
        store: { promos: [promo('a', { conditionIds: ['guests'] })] },
        overrides: { 'store.placements.shelf_flyer.enabled': { guests: false } },
      }),
      <Conditions />,
    )

    const used = (await screen.findByRole('heading', { name: 'Used by' })).closest('section') as HTMLElement
    expect(within(used).getByRole('link', { name: 'a' }).getAttribute('href')).toBe('/promos?id=a')
    expect(within(used).getByRole('link', { name: 'store.placements.shelf_flyer.enabled' })).toBeTruthy()

    fireEvent.click(screen.getByRole('button', { name: 'Delete' }))
    const refused = await screen.findByRole('dialog', { name: 'guests is still used' })
    expect(refused.textContent).toContain('Promos: a')
    expect(refused.textContent).toContain('Overrides: store.placements.shelf_flyer.enabled')
    expect(within(refused).queryByRole('button', { name: 'Delete' })).toBeNull()
  })

  test('gives a used condition a new id, and every reference in the draft follows it', async () => {
    renderEditor(
      new FakeApi({ conditions: [guests], store: { promos: [promo('a', { conditionIds: ['guests'] })] } }),
      <Conditions />,
    )

    expect((await screen.findByLabelText('Id')).hasAttribute('readonly')).toBe(true)
    fireEvent.click(screen.getByRole('button', { name: 'Give it a new id' }))
    const dialog = await screen.findByRole('dialog', { name: 'Give the condition a new id' })
    fireEvent.change(within(dialog).getByLabelText('New id'), { target: { value: 'not-members' } })
    fireEvent.click(within(dialog).getByRole('button', { name: 'Use the new id' }))

    const draft = saved() as { conditions: { id: string }[]; store: { promos: { conditionIds: string[] }[] } }
    expect(draft.conditions[0]?.id).toBe('not-members')
    expect(draft.store.promos[0]?.conditionIds).toEqual(['not-members'])
    expect(review().disabled).toBe(false)
  })

  test("lists the conditions on the rail in their order, which is the overrides' priority", async () => {
    renderEditor(new FakeApi({ conditions: [ios, guests] }), <Conditions />)

    const rail = await screen.findByRole('list', { name: 'Conditions, first match first' })
    expect(
      within(rail)
        .getAllByRole('button', { name: /^Move/ })
        .map((each) => each.getAttribute('aria-label')),
    ).toEqual(['Move ios, position 1 of 2', 'Move guests, position 2 of 2'])
  })
})

/**
 * Lays the rows of every list out one under the other, as a browser would. The test DOM has no
 * layout, and the rail's keyboard moves depend on each row's position.
 */
function layOutRows() {
  vi.spyOn(HTMLElement.prototype, 'getBoundingClientRect').mockImplementation(function (this: HTMLElement) {
    const row = this.closest('li')
    const at = row === null ? 0 : [...(row.parentElement?.children ?? [])].indexOf(row)
    return DOMRect.fromRect({ x: 0, y: at * 60, width: 300, height: 50 })
  })
}

const savedIds = () => (saved()?.conditions as { id: string }[] | undefined)?.map(({ id }) => id)

describe('the conditions rail from the keyboard', () => {
  afterEach(() => vi.restoreAllMocks())

  test('moves a condition down with Space, the arrow and Space, and keeps it selected', async () => {
    layOutRows()
    renderEditor(new FakeApi({ conditions: [ios, guests] }), <Conditions />)
    const rail = await screen.findByRole('list', { name: 'Conditions, first match first' })
    expect(await screen.findByRole('heading', { name: 'ios' })).toBeTruthy()

    const handle = within(rail).getByRole('button', { name: 'Move ios, position 1 of 2' })
    handle.focus()
    fireEvent.keyDown(handle, { code: 'Space', key: ' ' })
    fireEvent.keyDown(handle, { code: 'ArrowDown', key: 'ArrowDown' })
    fireEvent.keyDown(handle, { code: 'Space', key: ' ' })

    await vi.waitFor(() => expect(savedIds()).toEqual(['guests', 'ios']))
    expect(await screen.findByText('ios dropped at position 2 of 2.')).toBeTruthy()
    expect(screen.getByRole('heading', { name: 'ios' })).toBeTruthy()
    expect(screen.getByText('Priority 2 of 2')).toBeTruthy()
    expect(document.activeElement?.getAttribute('aria-label')).toBe('Move ios, position 2 of 2')
  })

  test('leaves a condition where it was on Escape', async () => {
    layOutRows()
    const api = new FakeApi({ conditions: [ios, guests] })
    renderEditor(api, <Conditions />)
    const rail = await screen.findByRole('list', { name: 'Conditions, first match first' })

    const handle = within(rail).getByRole('button', { name: 'Move ios, position 1 of 2' })
    handle.focus()
    fireEvent.keyDown(handle, { code: 'Space', key: ' ' })
    fireEvent.keyDown(handle, { code: 'ArrowDown', key: 'ArrowDown' })
    expect(await screen.findByText('ios is over position 2 of 2.')).toBeTruthy()
    fireEvent.keyDown(handle, { code: 'Escape', key: 'Escape' })

    expect(await screen.findByText('Move cancelled. ios is back at position 1 of 2.')).toBeTruthy()
    expect(within(rail).getByRole('button', { name: 'Move ios, position 1 of 2' })).toBeTruthy()
  })
})

describe('the conditions rail by pointer', () => {
  afterEach(() => vi.restoreAllMocks())

  test('moves a condition up when its handle is dragged past the row above', async () => {
    layOutRows()
    renderEditor(new FakeApi({ conditions: [ios, guests] }), <Conditions />)
    const rail = await screen.findByRole('list', { name: 'Conditions, first match first' })

    const handle = within(rail).getByRole('button', { name: 'Move guests, position 2 of 2' })
    const pointer = { pointerId: 1, isPrimary: true, button: 0 }
    fireEvent.pointerDown(handle, { ...pointer, clientY: 85 })
    fireEvent.pointerMove(handle, { ...pointer, clientY: 83 })
    expect(screen.queryByText(/Picked up/)).toBeNull()
    fireEvent.pointerMove(handle, { ...pointer, clientY: 30 })
    expect(await screen.findByText('Picked up guests, position 2 of 2.')).toBeTruthy()
    fireEvent.pointerMove(handle, { ...pointer, clientY: 20 })
    fireEvent.pointerUp(handle, { ...pointer, clientY: 20 })

    await vi.waitFor(() => expect(savedIds()).toEqual(['guests', 'ios']))
    expect(await screen.findByText('guests dropped at position 1 of 2.')).toBeTruthy()
  })
})
