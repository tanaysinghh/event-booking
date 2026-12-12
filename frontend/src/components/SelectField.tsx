import { useId, type SelectHTMLAttributes } from 'react'

type Props = SelectHTMLAttributes<HTMLSelectElement> & { label: string; error?: string }

export function SelectField({ label, error, children, className = '', ...select }: Props) {
  const id = useId()
  const messageId = `${id}-message`
  return (
    <div className={`field ${className}`}>
      <label htmlFor={id}>{label}</label>
      <select id={id} aria-invalid={error ? true : undefined} aria-describedby={error ? messageId : undefined} {...select}>
        {children}
      </select>
      {error && (
        <p id={messageId} className="field-error">
          {error}
        </p>
      )}
    </div>
  )
}
