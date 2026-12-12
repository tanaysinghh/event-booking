import { useEffect, useId, useRef, useState } from 'react'

type Props = {
  label: string
  prompt: string
  confirmLabel: string
  keepLabel: string
  onConfirm: () => Promise<void>
  tone?: 'danger' | 'secondary'
}

/**
 * A destructive action asks inline before it runs: no modal, because nothing else needs to be blocked.
 * Focus moves to the safe choice when the question appears.
 */
export function ConfirmAction({ label, prompt, confirmLabel, keepLabel, onConfirm, tone = 'danger' }: Props) {
  const [asking, setAsking] = useState(false)
  const [busy, setBusy] = useState(false)
  const keepRef = useRef<HTMLButtonElement>(null)
  const promptId = useId()

  useEffect(() => {
    if (asking) keepRef.current?.focus()
  }, [asking])

  if (!asking) {
    return (
      <button type="button" className={tone === 'danger' ? 'btn-secondary !border-danger !text-danger' : 'btn-secondary'} onClick={() => setAsking(true)}>
        {label}
      </button>
    )
  }
  return (
    // The group is named by the question, so moving focus into it announces what is being decided.
    <div role="group" aria-labelledby={promptId} className="flex basis-full flex-wrap items-center justify-end gap-2 rounded-xl border-2 border-danger bg-danger-soft p-3">
      <p id={promptId} className="mr-auto font-semibold text-danger">
        {prompt}
      </p>
      <button ref={keepRef} type="button" className="btn-secondary" onClick={() => setAsking(false)} disabled={busy}>
        {keepLabel}
      </button>
      <button
        type="button"
        className="btn-danger"
        disabled={busy}
        onClick={async () => {
          setBusy(true)
          try {
            await onConfirm()
          } finally {
            setBusy(false)
            setAsking(false)
          }
        }}
      >
        {busy ? 'Working…' : confirmLabel}
      </button>
    </div>
  )
}
