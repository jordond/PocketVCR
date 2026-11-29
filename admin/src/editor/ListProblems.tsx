import type { Problem } from '../lib/draft'
import { ErrorText } from '../ui/Field'

/**
 * Shows the problems the publish check reports on the list at `path` itself, not on one of its
 * entries (two entries under one id, say), across the whole editor.
 */
export function ListProblems({ problems, path }: { problems: Problem[]; path: string }) {
  return problems
    .filter((problem) => problem.path === path)
    .map((problem) => (
      <div key={problem.message} className="lg:col-span-2">
        <ErrorText>{problem.message}</ErrorText>
      </div>
    ))
}
