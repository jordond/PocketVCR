import { KitError } from '@jordond/kit'
import type { Prompt } from '../commands/_lib/confirm'

/**
 * A prompt that answers `answer` (null: the person cancels) and records each question it was asked.
 */
export function fakePrompt(answer: string | null, heard: string[] = []): { prompt: Prompt; asked: string[] } {
  const asked: string[] = []
  return {
    asked,
    prompt: (question) => {
      asked.push(question)
      heard.push('confirm')
      return Promise.resolve(answer)
    },
  }
}

/**
 * The {@link KitError} `run` fails with. Any other outcome fails the test.
 */
export async function failure(run: Promise<void>): Promise<KitError> {
  try {
    await run
  } catch (err) {
    if (err instanceof KitError) return err
    throw err
  }
  throw new Error('expected the write to be refused')
}
