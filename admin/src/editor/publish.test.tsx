import { cleanup, fireEvent, screen, waitFor, within } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, test, vi } from 'vitest'
import { Placements } from '../pages/Placements'
import { FakeApi, promo, renderEditor } from '../test/fake-api'

beforeEach(() => sessionStorage.clear())

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
})

const flyerSwitch = () => screen.findByRole('switch', { name: 'Flyer on the shelf: shown' })

/**
 * Switches the flyer off on the placements screen, which makes one change.
 */
async function switchFlyerOff() {
  fireEvent.click(await flyerSwitch())
  return screen.findByText(/not published, made over/)
}

const dialog = (name: string) => screen.getByRole('dialog', { name })

describe('a change', () => {
  test('shows the bar with its count, and Discard puts the draft back', async () => {
    renderEditor(new FakeApi({ store: { promos: [promo('a')] } }), <Placements />)

    const bar = await switchFlyerOff()
    expect(bar.textContent).toContain('1 change not published, made over v1.')

    fireEvent.click(screen.getByRole('button', { name: 'Discard' }))
    fireEvent.click(within(dialog('Discard every change?')).getByRole('button', { name: 'Discard' }))

    await waitFor(() => expect(screen.queryByText(/not published/)).toBeNull())
    expect((await flyerSwitch()).getAttribute('aria-checked')).toBe('true')
  })

  test('is reviewed in a dialog with its diff and a note, and published made against the version read', async () => {
    const api = new FakeApi({ store: { promos: [promo('a')] } })
    renderEditor(api, <Placements />)
    await switchFlyerOff()

    fireEvent.click(screen.getByRole('button', { name: 'Review' }))
    const review = dialog('Review and publish')
    const row = within(review).getByRole('rowheader', { name: 'store.placements.shelf_flyer' })
    expect(row.closest('tr')?.textContent).toMatch(/Not set\{\s*"enabled": false\s*\}$/)
    fireEvent.change(within(review).getByLabelText('Note'), { target: { value: 'flyer off for the launch' } })
    fireEvent.click(within(review).getByRole('button', { name: 'Publish' }))

    expect(await screen.findByText('Published v2.')).toBeTruthy()
    expect(api.calls.find((call) => call.call === 'PUT /api/config')?.body).toEqual({
      config: { store: { placements: { shelf_flyer: { enabled: false } } } },
      baseVersion: 1,
      note: 'flyer off for the launch',
    })
    expect(api.newest?.config).toMatchObject({ store: { placements: { shelf_flyer: { enabled: false } } } })
  })

  test('removing an entry is sent as null, giving the placement back to the app', async () => {
    const api = new FakeApi({ store: { placements: { shelf_flyer: { enabled: false } } } })
    renderEditor(api, <Placements />)

    const flyer = (await flyerSwitch()).closest('section')
    fireEvent.click(within(flyer as HTMLElement).getByRole('button', { name: "Use the app's default" }))
    fireEvent.click(await screen.findByRole('button', { name: 'Review' }))
    fireEvent.click(within(dialog('Review and publish')).getByRole('button', { name: 'Publish' }))

    await screen.findByText('Published v2.')
    expect(api.calls.find((call) => call.call === 'PUT /api/config')?.body).toMatchObject({
      config: { store: { placements: { shelf_flyer: null } } },
    })
  })
})

describe('a conflict', () => {
  test('says someone published since, shows what changed underneath, and keeps my changes over it', async () => {
    const api = new FakeApi({ store: { promos: [promo('a')] } })
    renderEditor(api, <Placements />)
    await switchFlyerOff()
    api.append({ store: { promos: [promo('a'), promo('b')] } })

    fireEvent.click(screen.getByRole('button', { name: 'Review' }))
    fireEvent.click(within(dialog('Review and publish')).getByRole('button', { name: 'Publish' }))

    const conflict = await screen.findByRole('dialog', { name: 'Someone published since' })
    expect(conflict.textContent).toContain('Your changes were made over v1, and v2 has been published since.')
    expect(within(conflict).getByRole('rowheader', { name: 'store.promos[b]' })).toBeTruthy()
    expect(conflict.textContent).toContain('None of your changes touches what changed underneath.')

    fireEvent.click(within(conflict).getByRole('button', { name: 'Reload and keep my changes' }))
    expect((await screen.findByText(/not published, made over/)).textContent).toContain('made over v2.')

    fireEvent.click(screen.getByRole('button', { name: 'Review' }))
    fireEvent.click(within(dialog('Review and publish')).getByRole('button', { name: 'Publish' }))
    await screen.findByText('Published v3.')
    expect(api.calls.filter((call) => call.call === 'PUT /api/config').at(-1)?.body).toMatchObject({ baseVersion: 2 })
    expect(api.newest?.config).toMatchObject({
      store: { placements: { shelf_flyer: { enabled: false } }, promos: [{ id: 'a' }, { id: 'b' }] },
    })
  })

  test('marks what both changed, and Discard takes the newer version', async () => {
    const api = new FakeApi({})
    renderEditor(api, <Placements />)
    await switchFlyerOff()
    api.append({ store: { placements: { shelf_flyer: { enabled: true } } } })

    fireEvent.click(screen.getByRole('button', { name: 'Review' }))
    fireEvent.click(within(dialog('Review and publish')).getByRole('button', { name: 'Publish' }))

    const conflict = await screen.findByRole('dialog', { name: 'Someone published since' })
    expect(within(conflict).getByText(/You changed this too/)).toBeTruthy()
    fireEvent.click(within(conflict).getByRole('button', { name: 'Discard my changes' }))

    await waitFor(() => expect(screen.queryByText(/not published/)).toBeNull())
    expect((await flyerSwitch()).getAttribute('aria-checked')).toBe('true')
  })
})

describe('a refused publish', () => {
  test('lists the problems the api sent one by one, at their paths', async () => {
    const api = new FakeApi({})
    renderEditor(api, <Placements />)
    await switchFlyerOff()
    api.fetch.mockImplementationOnce(async () =>
      Response.json(
        {
          error: {
            code: 'BAD_REQUEST',
            message: '✖ the message is not read when problems are sent',
            problems: [
              { path: ['store', 'placements', 'shelf_flyer', 'enabled'], message: 'cannot today' },
              { path: [], message: 'nor tomorrow' },
            ],
          },
        },
        { status: 400 },
      ),
    )

    fireEvent.click(screen.getByRole('button', { name: 'Review' }))
    const review = dialog('Review and publish')
    fireEvent.click(within(review).getByRole('button', { name: 'Publish' }))

    expect(await within(review).findByText('2 problems to fix before publishing')).toBeTruthy()
    expect(review.textContent).toContain('store.placements.shelf_flyer.enabled: cannot today')
    expect(review.textContent).toContain('nor tomorrow')
    expect(review.textContent).not.toContain('the message is not read')
  })

  test('with no problems sent, lists every problem named in its message, and Publish waits on them', async () => {
    const api = new FakeApi({})
    renderEditor(api, <Placements />)
    await switchFlyerOff()
    // The api refuses what the draft's own check let through: the document it holds
    // now refuses the merge.
    api.fetch.mockImplementationOnce(async () =>
      Response.json(
        { error: { code: 'BAD_REQUEST', message: '✖ cannot today\n  → at store.placements.shelf_flyer.enabled' } },
        { status: 400 },
      ),
    )

    fireEvent.click(screen.getByRole('button', { name: 'Review' }))
    const review = dialog('Review and publish')
    fireEvent.click(within(review).getByRole('button', { name: 'Publish' }))

    expect(await within(review).findByText('1 problem to fix before publishing')).toBeTruthy()
    expect(review.textContent).toContain('store.placements.shelf_flyer.enabled: cannot today')
    expect((within(review).getByRole('button', { name: 'Publish' }) as HTMLButtonElement).disabled).toBe(true)
  })
})

describe('the draft over a reload', () => {
  test('is kept in the session and comes back over the same version', async () => {
    const api = new FakeApi({})
    const first = renderEditor(api, <Placements />)
    await switchFlyerOff()
    first.unmount()

    renderEditor(api, <Placements />)

    expect((await screen.findByText(/not published, made over/)).textContent).toContain('1 change')
    expect((await flyerSwitch()).getAttribute('aria-checked')).toBe('false')
  })
})

describe('JSON typed and not applied', () => {
  test('is kept through a switch of tab, and warned of when the draft changes under it', async () => {
    renderEditor(new FakeApi({}), <Placements />)
    await flyerSwitch()

    fireEvent.click(screen.getByRole('tab', { name: 'JSON' }))
    fireEvent.change(screen.getByLabelText('The draft, as JSON'), { target: { value: '{"schema":1}' } })
    fireEvent.click(screen.getByRole('tab', { name: 'Placements' }))
    fireEvent.click(await flyerSwitch())
    fireEvent.click(screen.getByRole('tab', { name: 'JSON, not applied' }))

    expect((screen.getByLabelText('The draft, as JSON') as HTMLTextAreaElement).value).toBe('{"schema":1}')
    expect(screen.getByRole('alert').textContent).toContain('The draft changed under these edits')
  })
  test('is thrown away by Discard with the rest of the draft, and no longer asks before leaving', async () => {
    renderEditor(new FakeApi({}), <Placements />)
    await switchFlyerOff()
    fireEvent.click(screen.getByRole('tab', { name: 'JSON' }))
    fireEvent.change(screen.getByLabelText('The draft, as JSON'), { target: { value: '{"schema":1, broken' } })

    fireEvent.click(screen.getByRole('button', { name: 'Discard' }))
    fireEvent.click(within(dialog('Discard every change?')).getByRole('button', { name: 'Discard' }))

    expect(await screen.findByRole('tab', { name: 'JSON' })).toBeTruthy()
    expect((screen.getByLabelText('The draft, as JSON') as HTMLTextAreaElement).value).not.toContain('broken')
    const leaving = new Event('beforeunload', { cancelable: true })
    window.dispatchEvent(leaving)
    expect(leaving.defaultPrevented).toBe(false)
  })
})

describe('a cleared field', () => {
  test('is published as null, so the stored value goes back to its default', async () => {
    const api = new FakeApi({ store: { placements: { shelf_button: { enabled: true, style: 'foot' } } } })
    renderEditor(api, <Placements />)

    fireEvent.change(await screen.findByLabelText('Style'), { target: { value: '' } })
    fireEvent.click(await screen.findByRole('button', { name: 'Review' }))
    const review = dialog('Review and publish')
    expect(within(review).getByRole('rowheader', { name: 'store.placements.shelf_button.style' })).toBeTruthy()
    fireEvent.click(within(review).getByRole('button', { name: 'Publish' }))

    await screen.findByText('Published v2.')
    expect(api.calls.find((call) => call.call === 'PUT /api/config')?.body).toMatchObject({
      config: { store: { placements: { shelf_button: { style: null } } } },
    })
    expect(api.newest?.config).toMatchObject({ store: { placements: { shelf_button: { enabled: true } } } })
    expect(JSON.stringify(api.newest?.config)).not.toContain('foot')
  })
})
