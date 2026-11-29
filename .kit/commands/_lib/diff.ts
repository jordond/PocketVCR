/**
 * Lines kept around each change, so a changed line can be read where it sits.
 */
const CONTEXT = 2

/**
 * The lines of `after` against `before`, both printed as indented JSON: `- ` a line removed, `+ `
 * one added, `  ` one kept, `  …` for the kept lines left out between changes. Empty when the two
 * print the same.
 */
export function jsonDiff(before: unknown, after: unknown): string[] {
  const a = JSON.stringify(before, null, 2).split('\n')
  const b = JSON.stringify(after, null, 2).split('\n')
  // The longest common subsequence, from the end, so the walk below reads it front to back.
  const common: number[][] = Array.from({ length: a.length + 1 }, () => new Array<number>(b.length + 1).fill(0))
  for (let i = a.length - 1; i >= 0; i--) {
    for (let j = b.length - 1; j >= 0; j--) {
      common[i]![j] = a[i] === b[j] ? common[i + 1]![j + 1]! + 1 : Math.max(common[i + 1]![j]!, common[i]![j + 1]!)
    }
  }
  const lines: { mark: ' ' | '-' | '+'; text: string }[] = []
  let i = 0
  let j = 0
  while (i < a.length || j < b.length) {
    if (i < a.length && j < b.length && a[i] === b[j]) {
      lines.push({ mark: ' ', text: a[i++]! })
      j++
    } else if (j < b.length && (i === a.length || common[i]![j + 1]! >= common[i + 1]![j]!)) {
      lines.push({ mark: '+', text: b[j++]! })
    } else {
      lines.push({ mark: '-', text: a[i++]! })
    }
  }
  if (lines.every((line) => line.mark === ' ')) return []
  const near = (at: number): boolean =>
    lines.slice(Math.max(0, at - CONTEXT), at + CONTEXT + 1).some((line) => line.mark !== ' ')
  const out: string[] = []
  let skipped = false
  lines.forEach((line, at) => {
    if (line.mark !== ' ' || near(at)) {
      out.push(`${line.mark} ${line.text}`)
      skipped = false
    } else if (!skipped) {
      out.push('  …')
      skipped = true
    }
  })
  return out
}
