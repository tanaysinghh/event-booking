import { Ticket } from '@phosphor-icons/react'
import type { ReactNode } from 'react'

/** Register and login share one ticket-shaped card: the stub names the product, the body holds the form. */
export function AuthLayout({ title, children }: { title: string; children: ReactNode }) {
  return (
    <main className="grid min-h-dvh place-items-center px-4 py-10">
      <div className="ticket w-full max-w-3xl md:grid md:grid-cols-[1fr_1.4fr]">
        <div className="ticket-stub flex flex-col justify-between gap-6 p-6 md:p-8">
          <p className="flex items-center gap-2 font-display text-xl">
            <Ticket size={28} weight="duotone" aria-hidden="true" /> Box Office
          </p>
          <p className="max-w-xs text-sm text-ink-soft">
            Concerts, conferences, matches and plays. Book seats in seconds and keep every ticket in one place.
          </p>
        </div>
        <section className="ticket-body p-6 md:p-8" aria-labelledby="auth-title">
          <h1 id="auth-title" className="mb-6 font-display text-3xl">
            {title}
          </h1>
          {children}
        </section>
      </div>
    </main>
  )
}
