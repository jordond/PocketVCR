import { cleanup, fireEvent, render, screen } from '@testing-library/react'
import { useState } from 'react'
import { afterEach, describe, expect, test } from 'vitest'
import { Tabs } from './Tabs'

afterEach(cleanup)

type View = 'form' | 'preview' | 'json'

function Editor() {
  const [view, setView] = useState<View>('form')
  return (
    <Tabs
      label="View"
      value={view}
      onChange={setView}
      tabs={[
        { value: 'form', label: 'Form' },
        { value: 'preview', label: 'Preview' },
        { value: 'json', label: 'JSON' },
      ]}
    >
      <p>Showing {view}</p>
    </Tabs>
  )
}

const tab = (name: string) => screen.getByRole('tab', { name })

function press(key: string) {
  const focused = document.activeElement
  if (focused === null) throw new Error('nothing has focus')
  fireEvent.keyDown(focused, { key })
}

describe('tabs', () => {
  test('the arrow keys choose the next and the previous tab, wrapping, and move focus with the choice', () => {
    render(<Editor />)
    tab('Form').focus()

    press('ArrowRight')
    expect(tab('Preview').getAttribute('aria-selected')).toBe('true')
    expect(document.activeElement).toBe(tab('Preview'))

    press('ArrowRight')
    press('ArrowRight')
    expect(document.activeElement).toBe(tab('Form'))

    press('ArrowLeft')
    expect(tab('JSON').getAttribute('aria-selected')).toBe('true')
    expect(screen.getByRole('tabpanel', { name: 'JSON' }).textContent).toBe('Showing json')
  })

  test('Home and End choose the first and the last tab', () => {
    render(<Editor />)
    tab('Form').focus()

    press('End')
    expect(document.activeElement).toBe(tab('JSON'))
    press('Home')
    expect(document.activeElement).toBe(tab('Form'))
  })

  test('only the chosen tab is in the tab order, and the panel after it', () => {
    render(<Editor />)

    expect(tab('Form').tabIndex).toBe(0)
    expect(tab('Preview').tabIndex).toBe(-1)
    expect(tab('JSON').tabIndex).toBe(-1)
    expect(screen.getByRole('tabpanel').tabIndex).toBe(0)
  })

  test('any other key leaves the choice as it is', () => {
    render(<Editor />)
    tab('Form').focus()

    press('a')
    expect(tab('Form').getAttribute('aria-selected')).toBe('true')
  })
})
