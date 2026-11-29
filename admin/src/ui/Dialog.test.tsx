import { cleanup, fireEvent, render, screen } from '@testing-library/react'
import { useState } from 'react'
import { afterEach, describe, expect, test } from 'vitest'
import { Dialog } from './Dialog'

afterEach(cleanup)

/**
 * Renders a page with a main region, and a button that opens a dialog and is removed once used.
 */
function Page() {
  const [open, setOpen] = useState(false)
  const [done, setDone] = useState(false)
  return (
    <main id="main" tabIndex={-1}>
      {!done && <button onClick={() => setOpen(true)}>Review</button>}
      {!done && (
        <Dialog open={open} onClose={() => setOpen(false)} title="Review and publish">
          <button onClick={() => setDone(true)}>Publish</button>
        </Dialog>
      )}
      {done && <p role="status">Published v7.</p>}
    </main>
  )
}

describe('a dialog', () => {
  test('gives focus back to its opener on closing', () => {
    render(<Page />)
    const opener = screen.getByRole('button', { name: 'Review' })
    opener.focus()
    fireEvent.click(opener)
    // Sends Escape, as the browser reports it to a modal dialog.
    fireEvent(screen.getByRole('dialog'), new Event('cancel', { cancelable: true }))

    expect(document.activeElement).toBe(opener)
  })

  test('gives focus to the main region when it goes with its opener, beside the status that says what happened', () => {
    render(<Page />)
    const opener = screen.getByRole('button', { name: 'Review' })
    opener.focus()
    fireEvent.click(opener)
    fireEvent.click(screen.getByRole('button', { name: 'Publish' }))

    expect(document.activeElement?.id).toBe('main')
    expect(screen.getByRole('status').textContent).toBe('Published v7.')
  })
})
