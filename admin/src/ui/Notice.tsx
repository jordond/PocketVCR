import type { ReactNode } from 'react'

export type NoticeTone = 'info' | 'warning' | 'error'

const Look: Record<NoticeTone, string> = {
  info: 'border-ink bg-white',
  warning: 'border-ink bg-yellow',
  error: 'border-danger bg-white',
}

/**
 * Shows a message box on the page. `warning` is yellow and `error` is white with a danger outline,
 * and both are read out at once (`alert`). `info` is white and read out when it changes (`status`).
 * Each starts with a title in words, so nothing depends on colour alone.
 */
export function Notice({
  tone = 'info',
  title,
  children,
  action,
}: {
  tone?: NoticeTone
  title: string
  children?: ReactNode
  action?: ReactNode
}) {
  return (
    <div
      role={tone === 'info' ? 'status' : 'alert'}
      className={`flex flex-col gap-2 rounded-xs border-3 p-4 shadow-sm ${Look[tone]}`}
    >
      <p className={`font-display text-base leading-[18px] ${tone === 'error' ? 'text-danger' : ''}`}>{title}</p>
      {children !== undefined && <div className="flex flex-col gap-1">{children}</div>}
      {action !== undefined && <div className="flex flex-wrap gap-3 pt-1">{action}</div>}
    </div>
  )
}

/**
 * Shows a line that says the page is reading or writing, read out politely.
 */
export function Pending({ children }: { children: ReactNode }) {
  return (
    <p role="status" className="text-muted">
      {children}
    </p>
  )
}
