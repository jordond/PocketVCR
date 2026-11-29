import type { Problem } from '../lib/draft'

const where = (path: string): string => (path === '' ? 'The document' : path)

export function ProblemList({ problems, id }: { problems: Problem[]; id?: string }) {
  if (problems.length === 0) return null
  return (
    <div id={id} className="rounded-xs border-3 border-danger bg-white p-4">
      <p className="font-display text-base leading-[18px] text-danger">
        {problems.length === 1
          ? '1 problem to fix before publishing'
          : `${problems.length} problems to fix before publishing`}
      </p>
      <ul className="mt-2 flex list-none flex-col gap-1.5">
        {problems.map((problem) => (
          <li key={`${problem.path}:${problem.message}`} className="text-sm">
            <span aria-hidden="true" className="text-danger">
              ✖{' '}
            </span>
            <code className="font-bold">{where(problem.path)}</code>: {problem.message}
          </li>
        ))}
      </ul>
    </div>
  )
}

/**
 * Returns the problems at `path` or under it, so a field or a promo can show its own.
 */
export const problemsAt = (problems: Problem[], path: string): Problem[] =>
  problems.filter((problem) => problem.path === path || problem.path.startsWith(`${path}.`))

/**
 * Returns the first problem exactly at `path`, for a field's error text.
 */
export const errorAt = (problems: Problem[], path: string): string | undefined =>
  problems.find((problem) => problem.path === path)?.message
