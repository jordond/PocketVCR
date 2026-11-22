import { cleanup, fireEvent, screen, within } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, test, vi } from 'vitest'
import { FakeApi, promo, renderEditor } from '../test/fake-api'
import { History } from './History'

beforeEach(() => sessionStorage.clear())

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
})

const versionButton = (version: number) => screen.findByRole('button', { name: new RegExp(`^v${version}\\b`) })

describe('the history', () => {
  test('lists every version newest first, and shows one against the one before', async () => {
    renderEditor(
      new FakeApi({ store: { promos: [promo('a')] } }, { store: { promos: [promo('a', { tag: 'new' })] } }),
      <History />,
    )

    const versions = await screen.findByRole('navigation', { name: 'Versions' })
    expect((await within(versions).findAllByRole('button')).map((button) => button.textContent?.slice(0, 2))).toEqual([
      'v2',
      'v1',
    ])

    fireEvent.click(await versionButton(2))

    expect(await screen.findByRole('rowheader', { name: 'store.promos[a].tag' })).toBeTruthy()
    expect(screen.getByText('This is the newest version.')).toBeTruthy()
  })

  test('rolls back through the review, made against the newest version, and the newest is then that document', async () => {
    const api = new FakeApi({ store: { promos: [promo('a')] } }, { store: { promos: [] } })
    renderEditor(api, <History />)

    fireEvent.click(await versionButton(1))
    fireEvent.click(await screen.findByRole('button', { name: 'Roll back to this' }))
    const dialog = screen.getByRole('dialog', { name: 'Roll back to v1' })
    expect(within(dialog).getByRole('rowheader', { name: 'store.promos[a]' })).toBeTruthy()
    fireEvent.change(within(dialog).getByLabelText('Note'), { target: { value: 'bring a back' } })
    fireEvent.click(within(dialog).getByRole('button', { name: 'Roll back' }))

    expect(await screen.findByText('v1 is published again as v3.')).toBeTruthy()
    expect(api.calls.find((call) => call.call === 'POST /api/config/rollback')?.body).toEqual({
      version: 1,
      baseVersion: 2,
      note: 'bring a back',
    })
    expect(api.newest?.config).toMatchObject({ store: { promos: [{ id: 'a' }] } })
  })

  test('says so when another version landed first, and writes nothing', async () => {
    const api = new FakeApi({ store: { promos: [promo('a')] } }, { store: { promos: [] } })
    renderEditor(api, <History />)
    fireEvent.click(await versionButton(1))
    await screen.findByRole('button', { name: 'Roll back to this' })
    api.append({ store: { featured: ['card'] } })

    fireEvent.click(screen.getByRole('button', { name: 'Roll back to this' }))
    fireEvent.click(
      within(screen.getByRole('dialog', { name: 'Roll back to v1' })).getByRole('button', { name: 'Roll back' }),
    )

    const refused = await screen.findByRole('alert')
    expect(refused.textContent).toContain('Not rolled back')
    expect(refused.textContent).toContain('v3 is the newest now')
    expect(api.rows).toHaveLength(3)
  })

  test('says when nothing is published', async () => {
    renderEditor(new FakeApi(), <History />)

    expect(await screen.findByRole('heading', { name: 'Nothing published yet' })).toBeTruthy()
  })

  test('pages on from the oldest row shown, and leaves no gap when a publish moves the first page along', async () => {
    const api = new FakeApi(
      ...Array.from({ length: 21 }, (_, at) => ({ store: { featured: at % 2 === 0 ? ['card'] : [] } })),
    )
    renderEditor(api, <History />)
    const versions = await screen.findByRole('navigation', { name: 'Versions' })
    const listed = async () =>
      (await within(versions).findAllByRole('button', { name: /^v\d+\b/ })).map(
        (button) => button.querySelector('.font-display')?.textContent,
      )

    fireEvent.click(await within(versions).findByRole('button', { name: 'Older versions' }))
    await within(versions).findByRole('button', { name: /^v1\b/ })

    fireEvent.click(await versionButton(1))
    fireEvent.click(await screen.findByRole('button', { name: 'Roll back to this' }))
    fireEvent.click(
      within(screen.getByRole('dialog', { name: 'Roll back to v1' })).getByRole('button', { name: 'Roll back' }),
    )
    await screen.findByText('v1 is published again as v22.')
    await within(versions).findByRole('button', { name: /^v22\b/ })

    expect(await listed()).toEqual(Array.from({ length: 22 }, (_, at) => `v${22 - at}`))
  })
})
