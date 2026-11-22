import { cleanup, fireEvent, screen, within } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, test, vi } from 'vitest'
import { FakeApi, renderEditor } from '../test/fake-api'
import { Placements } from './Placements'

beforeEach(() => sessionStorage.clear())

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
})

const saved = () =>
  (JSON.parse(sessionStorage.getItem('pocketvcr-admin-draft') ?? '{}') as { draft?: Record<string, unknown> }).draft

const guests = { id: 'guests', label: 'Guests', criteria: { member: false } }
const ios = { id: 'ios', label: 'iOS', criteria: { platforms: ['ios'] } }
const flyer = 'store.placements.shelf_flyer.enabled'

/** The card of the placement whose title is [title]. */
const card = async (title: string) =>
  (await screen.findByRole('heading', { name: title })).closest('section') as HTMLElement

describe("a placement's overrides", () => {
  test('are added for a condition, changed and removed, in the conditions’ order', async () => {
    renderEditor(new FakeApi({ conditions: [ios, guests] }), <Placements />)
    const flyerCard = await card('Flyer on the shelf')

    fireEvent.change(within(flyerCard).getByLabelText('Condition for shown'), { target: { value: 'guests' } })
    fireEvent.click(within(flyerCard).getAllByRole('button', { name: 'Add an override' })[0] as HTMLElement)
    expect(saved()?.overrides).toEqual({ [flyer]: { guests: false } })

    fireEvent.click(within(flyerCard).getAllByRole('button', { name: 'Add an override' })[0] as HTMLElement)
    expect(saved()?.overrides).toEqual({ [flyer]: { guests: false, ios: false } })
    const order = within(flyerCard)
      .getAllByRole('link')
      .map((link) => link.textContent)
    expect(order).toEqual(['iOS', 'Guests'])

    fireEvent.change(within(flyerCard).getByLabelText('Shown for iOS'), { target: { value: 'on' } })
    expect(saved()?.overrides).toEqual({ [flyer]: { guests: false, ios: true } })

    fireEvent.click(within(flyerCard).getAllByRole('button', { name: 'Remove' })[0] as HTMLElement)
    expect(saved()?.overrides).toEqual({ [flyer]: { guests: false } })
  })

  test('with no conditions, say to make one first', async () => {
    renderEditor(new FakeApi({}), <Placements />)
    const flyerCard = await card('Flyer on the shelf')

    expect(within(flyerCard).getAllByRole('link', { name: 'make a condition' }).length).toBeGreaterThan(0)
  })
})
