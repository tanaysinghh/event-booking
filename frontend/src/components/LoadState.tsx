import { Ticket } from '@phosphor-icons/react'
import type { ReactNode } from 'react'
import { ErrorNotice } from './ErrorNotice'

/** Placeholder tickets for the eye; the status carries the words for screen readers. */
export function Loading({ label }: { label: string }) {
  return (
    <div>
      <p role="status" className="sr-only">
        {label}
      </p>
      <div className="grid gap-5 lg:grid-cols-2" aria-hidden="true">
        {[0, 1, 2, 3].map((n) => (
          <div key={n} data-testid="skeleton-ticket" className="ticket skeleton flex flex-col sm:flex-row">
            <div className="ticket-stub h-14 sm:h-auto sm:w-28" />
            <div className="flex-1 space-y-3 p-5">
              <div className="skeleton-bar h-4 w-24" />
              <div className="skeleton-bar h-7 w-3/4" />
              <div className="skeleton-bar h-4 w-1/2" />
              <div className="skeleton-bar h-9 w-28" />
            </div>
          </div>
        ))}
      </div>
    </div>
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
    <div className="empty-ticket mx-auto max-w-md px-8 py-10 text-center">
      <Ticket size={44} weight="duotone" aria-hidden="true" className="mx-auto mb-3 text-ink-soft" />
      <p className="font-display text-2xl">{title}</p>
      {children && <div className="mt-2 text-ink-soft">{children}</div>}
    </div>
  )
}
