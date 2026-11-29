// The guard in front of a write to the account's stores: production, which no one should reach by
// pasting an example with `--remote` added. It is for a person at a terminal only: they read what
// would be written and type a word to go on. No flag skips it, `--yes` included, and with no
// terminal it refuses.
import { ExitCode, KitError } from '@jordond/kit'

/**
 * Asks `question` and resolves with the line typed, or null when the person cancels (Ctrl-C, Ctrl-D).
 */
export type Prompt = (question: string) => Promise<string | null>

export type Confirmation = {
  /**
   * What would be written and where, shown before the question.
   */
  target: readonly string[]
  word: string
  /**
   * A person can answer: kit's `interactive` flag (a terminal, not CI, not `--json`).
   */
  interactive: boolean
  /**
   * How the question is put. A test passes its own.
   */
  prompt?: Prompt
  /**
   * Where `target` is shown: stderr unless a test says otherwise.
   */
  show?: (line: string) => void
}

/**
 * Resolves once `word` is typed at the prompt. Throws a {@link KitError} before anything is written
 * when no one can be asked (`interactive` false), when the person cancels, or when the answer is
 * anything but `word`.
 */
export async function confirmWrite({
  target,
  word,
  interactive,
  prompt = readLine,
  show = (line) => process.stderr.write(`${line}\n`),
}: Confirmation): Promise<void> {
  if (!interactive) {
    throw new KitError(
      'refusing to write the remote stores: a person has to confirm it, and there is no terminal to ask',
      'Run it from a terminal',
      ExitCode.usage,
    )
  }
  for (const line of target) show(line)
  const answer = await prompt(`Type ${word} to write this, anything else stops: `)
  if (answer === null) throw new KitError('Cancelled, so nothing was written', undefined, ExitCode.interrupted)
  if (answer.trim() !== word) {
    throw new KitError('not confirmed, so nothing was written', undefined, ExitCode.failed)
  }
}

/**
 * A prompt can come after seconds of reads. Whatever was typed meanwhile is still queued in the tty
 * and would be read as the answer. This discards it, as kit's own prompts do.
 */
async function drainTypeahead(): Promise<void> {
  const stdin = process.stdin
  if (!stdin.isTTY) return
  const discard = (): void => {}
  stdin.setRawMode(true)
  stdin.on('data', discard)
  stdin.resume()
  await Bun.sleep(50)
  stdin.off('data', discard)
  stdin.pause()
  stdin.setRawMode(false)
}

/**
 * The line typed at the terminal, or null on Ctrl-C or Ctrl-D. readline takes Ctrl-C itself while
 * it reads, so the interrupt is heard on the reader, not the process.
 */
async function readLine(question: string): Promise<string | null> {
  await drainTypeahead()
  const { createInterface } = await import('node:readline')
  const reader = createInterface({ input: process.stdin, output: process.stderr })
  return new Promise((resolve) => {
    let settled = false
    const settle = (answer: string | null): void => {
      if (settled) return
      settled = true
      reader.close()
      if (answer === null) process.stderr.write('\n')
      resolve(answer)
    }
    reader.on('SIGINT', () => settle(null))
    reader.on('close', () => settle(null))
    reader.question(question, (answer) => settle(answer))
  })
}
