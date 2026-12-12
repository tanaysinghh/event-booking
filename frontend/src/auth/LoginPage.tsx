import { useState, type FormEvent } from 'react'
import { Link, useLocation, useNavigate } from 'react-router'
import { ApiError } from '../api/client'
import { ErrorNotice } from '../components/ErrorNotice'
import { Field } from '../components/Field'
import { useAuth } from './AuthContext'
import { AuthLayout } from './AuthLayout'

type Errors = { email?: string; password?: string }

export function LoginPage() {
  const { login } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const state = (location.state ?? {}) as { from?: string; notice?: string }
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [errors, setErrors] = useState<Errors>({})
  const [failure, setFailure] = useState<unknown>(null)
  const [busy, setBusy] = useState(false)

  async function submit(event: FormEvent) {
    event.preventDefault()
    const found: Errors = {}
    if (!email.trim()) found.email = 'Enter your email.'
    if (!password) found.password = 'Enter your password.'
    setErrors(found)
    setFailure(null)
    if (Object.keys(found).length) return
    setBusy(true)
    try {
      await login(email, password)
      navigate(state.from ?? '/', { replace: true })
    } catch (error) {
      // A wrong password stays here as a form error; it never ends a session (D-20).
      setFailure(error)
      if (error instanceof ApiError) setErrors(error.fieldErrors)
    } finally {
      setBusy(false)
    }
  }

  return (
    <AuthLayout title="Log in">
      {state.notice && (
        <p role="status" className="notice-info mb-4">
          {state.notice}
        </p>
      )}
      <form onSubmit={submit} noValidate className="space-y-4">
        <Field label="Email" type="email" autoComplete="email" value={email} onChange={(e) => setEmail(e.target.value)} error={errors.email} />
        <Field label="Password" type="password" autoComplete="current-password" value={password} onChange={(e) => setPassword(e.target.value)} error={errors.password} />
        <ErrorNotice error={failure} />
        <button type="submit" className="btn-primary w-full" disabled={busy}>
          {busy ? 'Logging in…' : 'Log in'}
        </button>
      </form>
      <p className="mt-6 text-sm text-ink-soft">
        New here? <Link to="/register" className="link">Create an account</Link>
      </p>
    </AuthLayout>
  )
}
