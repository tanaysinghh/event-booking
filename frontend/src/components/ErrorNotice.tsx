import { ApiError } from '../api/client'

/** Shows the server's own message with its stable code beside it, so users and support see the same thing. */
export function ErrorNotice({ error }: { error: unknown }) {
  if (!error) return null
  const { detail, code } =
    error instanceof ApiError ? error : { detail: 'Something went wrong. Please try again.', code: 'UNKNOWN_ERROR' }
  return (
    <div role="alert" className="notice-error">
      <p>{detail}</p>
      <code className="code-chip">{code}</code>
    </div>
  )
}
