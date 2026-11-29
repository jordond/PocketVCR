import { cleanup, render, screen } from '@testing-library/react'
import { afterEach, describe, expect, test } from 'vitest'
import { DiffTable } from './DiffTable'

afterEach(cleanup)

describe('a diff table', () => {
  test('flags a marked row with a mark and words, and reads out only the words', () => {
    render(
      <DiffTable
        caption="What changed"
        changes={[
          { path: 'store.promos[spring].tag', before: 'new', after: 'pick' },
          { path: 'store.featured', before: ['card'], after: ['store'] },
        ]}
        marked={['store.promos[spring]']}
        markLabel="You changed this too"
      />,
    )

    const flagged = screen.getByRole('rowheader', { name: 'store.promos[spring].tag You changed this too' })
    expect(flagged.textContent).toContain('✖')
    expect(screen.getByRole('rowheader', { name: 'store.featured' })).toBeTruthy()
  })
})
