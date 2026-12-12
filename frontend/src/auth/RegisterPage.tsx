import { useState, type FormEvent } from 'react'
import { Link, useNavigate } from 'react-router'
import { ApiError } from '../api/client'
import { ErrorNotice } from '../components/ErrorNotice'
import { Field } from '../components/Field'
import { useAuth } from './AuthContext'
import { AuthLayout } from './AuthLayout'

type Errors = { name?: string; email?: string; password?: string }

/** Mirrors SPEC A4 so most mistakes are caught before a round trip; the server re-checks everything. */
function validate(name: string, email: string, password: string): Errors {
  const errors: Errors = {}
  if (!name.trim()) errors.name = 'Enter your name.'
  else if (name.length > 100) errors.name = 'Use at most 100 characters.'
  if (!/^\S+@\S+\.\S+$/.test(email.trim())) errors.email = 'Enter a valid email address.'
  if (password.length < 8) errors.password = 'Use at least 8 characters.'
  else if (password.length > 72) errors.password = 'Use at most 72 characters.'
  // BCrypt reads only the first 72 bytes, and accented or symbol characters take several bytes each.
  else if (new TextEncoder().encode(password).length > 72) errors.password = 'This password is too long in bytes; use fewer special characters.'
  return errors
}

export function RegisterPage() {
  const { register } = useAuth()
  const navigate = useNavigate()
  const [name, setName] = useState('')
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [errors, setErrors] = useState<Errors>({})
  const [failure, setFailure] = useState<unknown>(null)
  const [busy, setBusy] = useState(false)

  async function submit(event: FormEvent) {
    event.preventDefault()
    const found = validate(name, email, password)
    setErrors(found)
    setFailure(null)
    if (Object.keys(found).length) return
    setBusy(true)
    try {
      await register(name.trim(), email, password)
      navigate('/', { replace: true })
    } catch (error) {
      setFailure(error)
      if (error instanceof ApiError) setErrors(error.fieldErrors)
    } finally {
      setBusy(false)
    }
  }

  return (
    <AuthLayout title="Create account">
      <form onSubmit={submit} noValidate className="space-y-4">
        <Field label="Name" autoComplete="name" value={name} onChange={(e) => setName(e.target.value)} error={errors.name} />
        <Field label="Email" type="email" autoComplete="email" value={email} onChange={(e) => setEmail(e.target.value)} error={errors.email} />
        <Field
          label="Password"
          type="password"
          autoComplete="new-password"
          value={password}
          onChange={(e) => setPassword(e.target.value)}
          error={errors.password}
          hint="8 to 72 characters."
        />
        <ErrorNotice error={failure} />
        <button type="submit" className="btn-primary w-full" disabled={busy}>
          {busy ? 'Creating account…' : 'Create account'}
        </button>
      </form>
      <p className="mt-6 text-sm text-ink-soft">
        Already have an account? <Link to="/login" className="link">Log in</Link>
      </p>
    </AuthLayout>
  )
}
