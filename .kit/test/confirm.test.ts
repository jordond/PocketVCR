import { describe, expect, test } from 'bun:test'
import { ExitCode } from '@jordond/kit'
import { confirmWrite } from '../commands/_lib/confirm'
import { failure, fakePrompt } from './fakes'

const target = ['Publishing to production as v4:', '  the remote D1 database pocketvcr-db']

describe('confirmWrite', () => {
  test('refuses without asking when there is no terminal, and points at one', async () => {
    const { prompt, asked } = fakePrompt('publish')
    const shown: string[] = []
    const err = await failure(
      confirmWrite({ target, word: 'publish', interactive: false, prompt, show: (l) => shown.push(l) }),
    )
    expect(err.exitCode).toBe(ExitCode.usage)
    expect(err.hint).toBe('Run it from a terminal')
    expect(asked).toEqual([])
    expect(shown).toEqual([])
  })

  test('refuses an answer that is not the word', async () => {
    const { prompt, asked } = fakePrompt('yes')
    const err = await failure(confirmWrite({ target, word: 'publish', interactive: true, prompt, show: () => {} }))
    expect(err.exitCode).toBe(ExitCode.failed)
    expect(err.message).toContain('nothing was written')
    expect(asked).toHaveLength(1)
  })

  test('refuses an empty answer', async () => {
    const { prompt } = fakePrompt('')
    await failure(confirmWrite({ target, word: 'publish', interactive: true, prompt, show: () => {} }))
  })

  test('stops as interrupted when the person cancels', async () => {
    const { prompt } = fakePrompt(null)
    const err = await failure(confirmWrite({ target, word: 'publish', interactive: true, prompt, show: () => {} }))
    expect(err.exitCode).toBe(ExitCode.interrupted)
    expect(err.message).toContain('nothing was written')
  })

  test('shows the target, then goes on once the word is typed', async () => {
    const { prompt, asked } = fakePrompt('  publish\n')
    const shown: string[] = []
    await confirmWrite({ target, word: 'publish', interactive: true, prompt, show: (l) => shown.push(l) })
    expect(shown).toEqual(target)
    expect(asked[0]).toContain('publish')
  })
})
