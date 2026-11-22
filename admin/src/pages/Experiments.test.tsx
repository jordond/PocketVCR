import { cleanup, fireEvent, screen, within } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, test, vi } from 'vitest'
import { FakeApi, promo, renderEditor } from '../test/fake-api'
import { Experiments } from './Experiments'

beforeEach(() => sessionStorage.clear())

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
})

type Arm = { variant: string; percent: { min: number; max: number } }
const saved = () =>
  (
    JSON.parse(sessionStorage.getItem('pocketvcr-admin-draft') ?? '{}') as {
      draft?: { experiments: { key: string; enabled?: boolean; arms: (Arm & Record<string, unknown>)[] }[] }
    }
  ).draft
const ranges = () => saved()?.experiments[0]?.arms.map((arm) => [arm.percent.min, arm.percent.max])
const review = () => screen.getByRole('button', { name: 'Review' }) as HTMLButtonElement
const arm = (variant: string, min: number, max: number, fields: Record<string, unknown> = {}) => ({
  variant,
  percent: { min, max },
  ...fields,
})

describe('the experiments screen', () => {
  test('with none, says what an experiment is; a new one is off and split 50/50', async () => {
    renderEditor(new FakeApi({}), <Experiments />)

    fireEvent.click(await screen.findByRole('button', { name: 'New experiment' }))

    expect(await screen.findByRole('heading', { name: 'new-test' })).toBeTruthy()
    expect(screen.getByRole('switch', { name: 'Running' }).getAttribute('aria-checked')).toBe('false')
    expect(screen.getByRole('img', { name: /control, buckets 0 to 49; test, buckets 50 to 99/ })).toBeTruthy()
    expect(screen.getAllByText('Control: changes nothing')).toHaveLength(2)
    expect(review().disabled).toBe(false)
  })

  test('splits by a preset, evenly, and by numbers, keeping every range valid', async () => {
    renderEditor(
      new FakeApi({ experiments: [{ key: 'flyer', arms: [arm('a', 0, 50), arm('b', 50, 100)] }] }),
      <Experiments />,
    )

    fireEvent.click(await screen.findByRole('button', { name: '10/90' }))
    expect(ranges()).toEqual([
      [0, 10],
      [10, 100],
    ])

    const second = screen.getByRole('region', { name: 'Arm 2: b' })
    fireEvent.change(within(second).getByLabelText('From bucket'), { target: { value: '30' } })
    fireEvent.blur(within(second).getByLabelText('From bucket'))
    expect(ranges()).toEqual([
      [0, 30],
      [30, 100],
    ])

    fireEvent.click(screen.getByRole('button', { name: '33/33/34' }))
    expect(ranges()).toEqual([
      [0, 33],
      [33, 66],
      [66, 100],
    ])
    expect((screen.getByRole('button', { name: '50/50' }) as HTMLButtonElement).disabled).toBe(true)

    // Typed digit by digit, 7 then 70, the bound is written once, on Enter: no neighbour moves on the way.
    const thirdArm = screen.getByRole('region', { name: 'Arm 3: arm-3' })
    fireEvent.change(within(thirdArm).getByLabelText('From bucket'), { target: { value: '7' } })
    fireEvent.change(within(thirdArm).getByLabelText('From bucket'), { target: { value: '70' } })
    expect(ranges()).toEqual([
      [0, 33],
      [33, 66],
      [66, 100],
    ])
    fireEvent.keyDown(within(thirdArm).getByLabelText('From bucket'), { key: 'Enter' })
    expect(ranges()).toEqual([
      [0, 33],
      [33, 70],
      [70, 100],
    ])
    fireEvent.click(screen.getByRole('button', { name: '33/33/34' }))

    const third = screen.getAllByRole('button', { name: 'Remove arm' })[2]
    if (third !== undefined) fireEvent.click(third)
    expect(ranges()).toEqual([
      [0, 33],
      [33, 66],
    ])
    expect(screen.getByText(/34 of the 100 buckets are in no arm/)).toBeTruthy()
    // Split evenly is the published split again, so the draft has no changes left.
    fireEvent.click(screen.getByRole('button', { name: 'Split evenly' }))
    expect(screen.getByRole('img', { name: /a, buckets 0 to 49; b, buckets 50 to 99/ })).toBeTruthy()
    expect(saved()).toBeUndefined()
  })

  test('an arm that sets a placement is no longer the control', async () => {
    renderEditor(
      new FakeApi({ experiments: [{ key: 'flyer', arms: [arm('a', 0, 50), arm('b', 50, 100)] }] }),
      <Experiments />,
    )

    const second = await screen.findByRole('region', { name: 'Arm 2: b' })
    fireEvent.click(within(second).getByRole('button', { name: 'Set a placement' }))

    expect(within(second).queryByText('Control: changes nothing')).toBeNull()
    expect(saved()?.experiments[0]?.arms[1]).toEqual(
      arm('b', 50, 100, { overrides: { 'store.placements.shelf_button.enabled': false } }),
    )
    expect(review().disabled).toBe(false)
  })

  test('patches a promo with fields an arm may change', async () => {
    renderEditor(
      new FakeApi({
        store: { promos: [promo('horror-launch')] },
        experiments: [{ key: 'flyer', arms: [arm('a', 0, 50), arm('b', 50, 100)] }],
      }),
      <Experiments />,
    )

    const second = await screen.findByRole('region', { name: 'Arm 2: b' })
    fireEvent.click(within(second).getByRole('button', { name: 'Change a promo' }))
    fireEvent.change(within(second).getByLabelText('Change another field'), { target: { value: 'keepAfterTap' } })

    expect(saved()?.experiments[0]?.arms[1]).toEqual(
      arm('b', 50, 100, { promos: { 'horror-launch': { keepAfterTap: true } } }),
    )
    expect(review().disabled).toBe(false)
  })

  test('gives a new experiment a key never published, not only one the draft does not use', async () => {
    const api = new FakeApi({ experiments: [{ key: 'new-test', arms: [arm('a', 0, 100)] }] })
    api.append({ experiments: [] })
    renderEditor(api, <Experiments />)

    fireEvent.click(await screen.findByRole('button', { name: 'New experiment' }))

    expect(await screen.findByRole('heading', { name: 'new-test-2' })).toBeTruthy()
  })

  test('offers no new arm while the last arm reaches bucket 99', async () => {
    renderEditor(
      new FakeApi({ experiments: [{ key: 'flyer', arms: [arm('a', 0, 50), arm('b', 50, 100)] }] }),
      <Experiments />,
    )

    expect(((await screen.findByRole('button', { name: 'Add an arm' })) as HTMLButtonElement).disabled).toBe(true)
    fireEvent.change(screen.getAllByLabelText('Below bucket')[1] as HTMLElement, { target: { value: '90' } })
    fireEvent.blur(screen.getAllByLabelText('Below bucket')[1] as HTMLElement)
    fireEvent.click(screen.getByRole('button', { name: 'Add an arm' }))

    expect(ranges()).toEqual([
      [0, 50],
      [50, 90],
      [90, 100],
    ])
  })

  test('keeps a new experiment’s key open while it is typed through a published key', async () => {
    renderEditor(new FakeApi({ experiments: [{ key: 'flyer', arms: [arm('a', 0, 100)] }] }), <Experiments />)

    fireEvent.click(await screen.findByRole('button', { name: 'New experiment' }))
    await screen.findByRole('heading', { name: 'new-test' })
    for (const text of ['f', 'flyer', 'flyer_v2'])
      fireEvent.change(screen.getByLabelText('Key'), { target: { value: text } })

    expect(screen.getByLabelText('Key').hasAttribute('readonly')).toBe(false)
    expect(saved()?.experiments.map(({ key }) => key)).toEqual(['flyer', 'flyer_v2'])
  })

  test('decides again whether a key is fixed after a discard puts a published experiment back', async () => {
    const both = {
      experiments: [
        { key: 'flyer', arms: [arm('a', 0, 100)] },
        { key: 'second', arms: [arm('a', 0, 100)] },
      ],
    }
    renderEditor(new FakeApi(both), <Experiments />)
    const rail = await screen.findByRole('list', { name: 'Experiments, in the order they apply' })

    fireEvent.click(within(rail).getByText('second'))
    fireEvent.click(await screen.findByRole('button', { name: 'Delete' }))
    fireEvent.click(
      within(await screen.findByRole('dialog', { name: 'Delete second?' })).getByRole('button', { name: 'Delete' }),
    )
    fireEvent.click(screen.getByRole('button', { name: 'New experiment' }))
    expect(await screen.findByRole('heading', { name: 'new-test' })).toBeTruthy()
    expect(screen.getByLabelText('Key').hasAttribute('readonly')).toBe(false)

    fireEvent.click(screen.getByRole('button', { name: 'Discard' }))
    fireEvent.click(
      within(await screen.findByRole('dialog', { name: 'Discard every change?' })).getByRole('button', {
        name: 'Discard',
      }),
    )

    expect(await screen.findByRole('heading', { name: 'second' })).toBeTruthy()
    expect(screen.getByLabelText('Key').hasAttribute('readonly')).toBe(true)
  })

  test('fixes a published key, and says a range or variant change moves installs', async () => {
    renderEditor(
      new FakeApi({ experiments: [{ key: 'flyer', arms: [arm('a', 0, 50), arm('b', 50, 100)] }] }),
      <Experiments />,
    )

    expect((await screen.findByLabelText('Key')).hasAttribute('readonly')).toBe(true)
    expect(screen.getAllByText(/a change here moves installs between arms/).length).toBeGreaterThan(0)
    expect(screen.getByText(/1 of 40 experiment keys/)).toBeTruthy()
  })

  test('shows the warning of two experiments that may meet on both', async () => {
    const off = (key: string) => ({
      key,
      arms: [arm('off', 0, 100, { overrides: { 'store.placements.shelf_flyer.enabled': false } })],
    })
    renderEditor(new FakeApi({ experiments: [off('first'), off('second')] }), <Experiments />)

    expect((await screen.findAllByText(/second and first may share installs/)).length).toBe(1)
    const rail = screen.getByRole('list', { name: 'Experiments, in the order they apply' })
    fireEvent.click(within(rail).getByText('second'))
    expect(await screen.findByRole('heading', { name: 'second' })).toBeTruthy()
    expect((await screen.findAllByText(/second and first may share installs/)).length).toBe(1)
  })
})
