import { cleanup, fireEvent, screen, within } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, test, vi } from 'vitest'
import { FakeApi, promo, renderEditor } from '../test/fake-api'
import { Promos } from './Promos'

beforeEach(() => sessionStorage.clear())

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
})

/** The error tied to [control] by `aria-describedby`, or null. */
function errorOf(control: HTMLElement): string | null {
  const ids = control.getAttribute('aria-describedby')?.split(' ') ?? []
  const text = ids.map((id) => document.getElementById(id)?.textContent ?? '').find((each) => each.startsWith('✖'))
  return text === undefined ? null : text.replace(/^✖\s*/, '')
}

const review = () => screen.getByRole('button', { name: 'Review' }) as HTMLButtonElement

describe('the promos screen', () => {
  test('with none, says what a promo is and makes the first', async () => {
    renderEditor(new FakeApi({}), <Promos />)

    expect(await screen.findByRole('heading', { name: 'No promos yet' })).toBeTruthy()
    fireEvent.click(screen.getByRole('button', { name: 'New promo' }))

    expect(await screen.findByRole('heading', { name: 'new-promo' })).toBeTruthy()
  })

  test('holds a new promo back until it names a placement, saying so at the field', async () => {
    renderEditor(new FakeApi({}), <Promos />)
    fireEvent.click(await screen.findByRole('button', { name: 'New promo' }))

    const placements = await screen.findByRole('group', { name: 'Placements' })
    expect(errorOf(placements)).toBe('a promo names at least one placement')
    expect(review().disabled).toBe(true)

    fireEvent.click(within(placements).getByRole('checkbox', { name: 'Flyer on the shelf' }))

    expect(errorOf(placements)).toBeNull()
    expect(review().disabled).toBe(false)
  })

  test('refuses an id that is not a slug, and a to that is not after its from', async () => {
    renderEditor(new FakeApi({ store: { promos: [] } }), <Promos />)
    fireEvent.click(await screen.findByRole('button', { name: 'New promo' }))
    fireEvent.click(
      within(await screen.findByRole('group', { name: 'Placements' })).getByRole('checkbox', {
        name: 'Flyer on the shelf',
      }),
    )

    const id = screen.getByLabelText('Id')
    fireEvent.change(id, { target: { value: 'Horror Launch' } })
    expect(errorOf(id)).toBe('Use lower-case letters and digits, with single hyphens between words.')
    fireEvent.change(id, { target: { value: 'horror-launch' } })
    expect(errorOf(id)).toBeNull()

    fireEvent.change(screen.getByLabelText('From'), { target: { value: '2026-12-15T00:00' } })
    const to = screen.getByLabelText('To')
    fireEvent.change(to, { target: { value: '2026-12-01T00:00' } })
    expect(errorOf(to)).toMatch(/is not after from/)
    expect(review().disabled).toBe(true)
  })

  test('picks the target from the catalog, with no pack that comes with the app', async () => {
    renderEditor(new FakeApi({ store: { promos: [promo('horror-launch')] } }), <Promos />)

    const target = (await screen.findByLabelText('Target')) as HTMLSelectElement
    expect(target.value).toBe('pack:HorrorSleeves')
    const options = [...target.options].map((option) => option.value)
    expect(options).toContain('own_the_store')
    expect(options).not.toContain('pack:Rental')
  })

  test('fixes the id of a published promo, and changes it only through a new id', async () => {
    renderEditor(new FakeApi({ store: { promos: [promo('horror-launch')] } }), <Promos />)

    expect(((await screen.findByLabelText('Id')) as HTMLInputElement).readOnly).toBe(true)
    fireEvent.click(screen.getByRole('button', { name: 'Give it a new id' }))
    const dialog = screen.getByRole('dialog', { name: 'Give the promo a new id' })
    expect(dialog.textContent).toContain('it shows again to everyone')
    fireEvent.change(within(dialog).getByLabelText('New id'), { target: { value: 'horror-launch-2' } })
    fireEvent.click(within(dialog).getByRole('button', { name: 'Use the new id' }))

    expect(await screen.findByRole('heading', { name: 'horror-launch-2' })).toBeTruthy()
  })

  test('lists promos in priority order with their status, and duplicates and deletes one', async () => {
    renderEditor(
      new FakeApi({ store: { promos: [promo('first'), promo('ended', { to: '2020-01-01T00:00:00Z' })] } }),
      <Promos />,
    )

    const rail = await screen.findByRole('list', { name: 'Promos, first match first' })
    expect(
      within(rail)
        .getAllByRole('listitem')
        .map((row) => row.textContent),
    ).toEqual([expect.stringMatching(/^⠿1first.*Live$/), expect.stringMatching(/^⠿2ended.*Ended$/)])

    fireEvent.click(screen.getByRole('button', { name: 'Duplicate' }))
    expect(await screen.findByRole('heading', { name: 'first-copy' })).toBeTruthy()

    fireEvent.click(screen.getByRole('button', { name: 'Delete' }))
    fireEvent.click(
      within(screen.getByRole('dialog', { name: 'Delete first-copy?' })).getByRole('button', { name: 'Delete' }),
    )
    expect(within(rail).getAllByRole('listitem')).toHaveLength(2)
  })

  test("previews the tag in the app's words, and says why the promo is not shown", async () => {
    renderEditor(
      new FakeApi({ store: { promos: [promo('members', { audience: 'member', tag: 'pick' })] } }),
      <Promos />,
    )

    const preview = await screen.findByRole('region', { name: 'Preview' })
    expect(preview.textContent).toContain('Not shown now: it is for members')
    expect(preview.textContent).toContain('Staff pick')

    fireEvent.click(within(preview).getByRole('tab', { name: 'A member' }))
    expect(preview.textContent).toContain('Shown now')
  })

  test('keeps a date still being typed out of the draft, and writes it once it is one', async () => {
    renderEditor(new FakeApi({ store: { promos: [promo('a')] } }), <Promos />)

    const from = (await screen.findByLabelText('From')) as HTMLInputElement
    fireEvent.change(from, { target: { value: '0002-12-01T00:00' } })
    expect(from.value).toBe('0002-12-01T00:00')
    expect(screen.getByText(/Not a date yet/)).toBeTruthy()
    expect(screen.queryByText(/not published/)).toBeNull()

    fireEvent.change(from, { target: { value: '2026-12-01T00:00' } })
    expect(from.value).toBe('2026-12-01T00:00')
    expect(screen.getByText(/^Stored as 2026-12-0/)).toBeTruthy()
  })
})

describe("the form's own state", () => {
  test('belongs to its promo: a date half typed is not shown against the next promo after a delete', async () => {
    renderEditor(new FakeApi({ store: { promos: [promo('a'), promo('b')] } }), <Promos />)

    const from = (await screen.findByLabelText('From')) as HTMLInputElement
    fireEvent.change(from, { target: { value: '0002-12-01T00:00' } })
    expect(from.value).toBe('0002-12-01T00:00')
    fireEvent.click(screen.getByRole('button', { name: 'Delete' }))
    fireEvent.click(within(screen.getByRole('dialog', { name: 'Delete a?' })).getByRole('button', { name: 'Delete' }))

    expect(await screen.findByRole('heading', { name: 'b' })).toBeTruthy()
    expect((screen.getByLabelText('From') as HTMLInputElement).value).toBe('')
    expect(screen.queryByText(/Not a date yet/)).toBeNull()
  })

  test('stays while the id of a new promo is typed, so a half-typed date is kept', async () => {
    renderEditor(new FakeApi({ store: { promos: [] } }), <Promos />)
    fireEvent.click(await screen.findByRole('button', { name: 'New promo' }))

    const from = (await screen.findByLabelText('From')) as HTMLInputElement
    fireEvent.change(from, { target: { value: '0002-12-01T00:00' } })
    fireEvent.change(screen.getByLabelText('Id'), { target: { value: '' } })
    fireEvent.change(screen.getByLabelText('Id'), { target: { value: 'horror' } })

    expect(screen.getByLabelText('From')).toBe(from)
    expect(from.value).toBe('0002-12-01T00:00')
  })

  test("keeps a promo's conditions through an edit of another field, and shows them under Shown to", async () => {
    const api = new FakeApi({
      conditions: [{ id: 'guests', label: 'Guests', criteria: { member: false } }],
      store: { promos: [promo('a', { conditionIds: ['guests'] })] },
    })
    renderEditor(api, <Promos />)

    fireEvent.click(await screen.findByRole('radio', { name: /Staff pick/ }))

    const saved = JSON.parse(sessionStorage.getItem('pocketvcr-admin-draft') ?? '{}') as {
      draft: { store: { promos: Record<string, unknown>[] } }
    }
    expect(saved.draft.store.promos[0]).toMatchObject({ tag: 'pick', conditionIds: ['guests'] })
    const shownTo = screen.getByRole('group', { name: 'Shown to' })
    expect((within(shownTo).getByRole('radio', { name: /Some conditions/ }) as HTMLInputElement).checked).toBe(true)
    expect((within(shownTo).getByRole('checkbox', { name: /Guests/ }) as HTMLInputElement).checked).toBe(true)
  })

  test('aims a promo at a condition, and back at everyone, under Shown to', async () => {
    const api = new FakeApi({
      conditions: [
        { id: 'guests', label: 'Guests', criteria: { member: false } },
        { id: 'ios', label: 'iOS', criteria: { platforms: ['ios'] } },
      ],
      store: { promos: [promo('a')] },
    })
    renderEditor(api, <Promos />)
    const saved = () =>
      (
        JSON.parse(sessionStorage.getItem('pocketvcr-admin-draft') ?? '{}') as {
          draft?: { store: { promos: Record<string, unknown>[] } }
        }
      ).draft?.store.promos[0]

    const shownTo = await screen.findByRole('group', { name: 'Shown to' })
    expect((within(shownTo).getByRole('radio', { name: /Everyone/ }) as HTMLInputElement).checked).toBe(true)
    fireEvent.click(within(shownTo).getByRole('radio', { name: /Some conditions/ }))
    expect(within(shownTo).getByText(/None picked yet/)).toBeTruthy()
    fireEvent.click(within(shownTo).getByRole('checkbox', { name: /iOS/ }))

    expect(saved()).toMatchObject({ conditionIds: ['ios'] })
    expect(review().disabled).toBe(false)

    fireEvent.click(within(shownTo).getByRole('radio', { name: /Everyone/ }))
    expect(saved()).toBeUndefined()
  })
})

describe('an entry of the promos list the form cannot read', () => {
  test('stays in its place through form edits, and problems stay on the promo they belong to', async () => {
    const api = new FakeApi({ store: { promos: [promo('a')] } })
    const base = api.newest?.config ?? {}
    sessionStorage.setItem(
      'pocketvcr-admin-draft',
      JSON.stringify({
        baseVersion: 1,
        base,
        draft: { ...base, store: { promos: [promo('a'), 42, promo('b', { placements: [] })] } },
      }),
    )
    renderEditor(api, <Promos />)

    const rail = await screen.findByRole('list', { name: 'Promos, first match first' })
    expect(within(rail).getAllByRole('listitem')[1]?.textContent).toContain('An entry the form cannot edit')
    fireEvent.click(within(rail).getByRole('button', { name: /Not a promo/ }))
    expect(await screen.findByRole('heading', { name: 'An entry the form cannot edit' })).toBeTruthy()
    expect(screen.getByRole('button', { name: 'Edit it in the JSON tab' })).toBeTruthy()

    fireEvent.click(within(rail).getByRole('button', { name: /^3\s*b/ }))
    const placements = await screen.findByRole('group', { name: 'Placements' })
    expect(errorOf(placements)).toBe('a promo names at least one placement')
    fireEvent.click(within(placements).getByRole('checkbox', { name: 'Flyer on the shelf' }))

    const saved = JSON.parse(sessionStorage.getItem('pocketvcr-admin-draft') ?? '{}') as {
      draft: { store: { promos: unknown[] } }
    }
    expect(saved.draft.store.promos).toEqual([promo('a'), 42, promo('b', { placements: ['shelf_flyer'] })])
  })
})
