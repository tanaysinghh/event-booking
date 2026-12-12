import type { ReactNode } from 'react'
import { ErrorNotice } from './ErrorNotice'

export function Loading({ label }: { label: string }) {
  return (
    <p role="status" className="py-16 text-center text-ink-soft">
      {label}
    </p>
  )
}

export function LoadError({ error, onRetry }: { error: unknown; onRetry: () => void }) {
  return (
    <div className="mx-auto max-w-xl space-y-4 py-10 text-center">
      <ErrorNotice error={error} />
      <button type="button" className="btn-secondary" onClick={onRetry}>
        Try again
      </button>
    </div>
  )
}

export function Empty({ title, children }: { title: string; children?: ReactNode }) {
  return (
    <div className="mx-auto max-w-md rounded-2xl border-2 border-dashed border-line px-6 py-12 text-center">
      <p className="font-display text-xl">{title}</p>
      {children && <div className="mt-2 text-ink-soft">{children}</div>}
    </div>
  )
}
