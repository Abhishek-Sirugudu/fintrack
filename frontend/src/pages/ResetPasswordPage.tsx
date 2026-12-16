import { useState } from 'react'
import type { FormEvent } from 'react'
import { ArrowRight, LockKeyhole } from 'lucide-react'
import { Link, useNavigate, useSearchParams } from 'react-router-dom'
import { ApiError } from '../services/apiClient'
import * as authApi from '../services/authApi'

function ResetPasswordPage() {
  const [searchParams] = useSearchParams()
  const navigate = useNavigate()
  const [token, setToken] = useState(searchParams.get('token') ?? '')
  const [newPassword, setNewPassword] = useState('')
  const [errorMessage, setErrorMessage] = useState('')
  const [submitting, setSubmitting] = useState(false)

  const handleSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    setErrorMessage('')
    setSubmitting(true)

    try {
      await authApi.resetPassword(token.trim(), newPassword)
      navigate('/login', {
        replace: true,
        state: { message: 'Your password has been reset. Please sign in.' },
      })
    } catch (error) {
      setErrorMessage(
        error instanceof ApiError
          ? error.message
          : 'Unable to reset your password.',
      )
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <div className="auth-card">
      <header className="auth-card__header">
        <p className="eyebrow">Account recovery</p>
        <h1>Choose a new password</h1>
        <p>Enter your reset token and a strong new password.</p>
      </header>

      {errorMessage && (
        <div className="form-message form-message--error">{errorMessage}</div>
      )}

      <form className="auth-form" onSubmit={handleSubmit}>
        <label className="form-field">
          <span>Reset token</span>
          <span className="form-control">
            <LockKeyhole size={18} />
            <input
              type="text"
              name="token"
              value={token}
              required
              onChange={(event) => setToken(event.target.value)}
            />
          </span>
        </label>

        <label className="form-field">
          <span>New password</span>
          <span className="form-control">
            <LockKeyhole size={18} />
            <input
              type="password"
              name="newPassword"
              autoComplete="new-password"
              minLength={8}
              maxLength={72}
              value={newPassword}
              required
              onChange={(event) => setNewPassword(event.target.value)}
            />
          </span>
        </label>

        <button
          className="button button--primary auth-submit"
          type="submit"
          disabled={submitting}
        >
          {submitting ? 'Resetting...' : 'Reset password'}
          {!submitting && <ArrowRight size={18} />}
        </button>
      </form>

      <p className="auth-card__switch">
        <Link to="/login">Back to sign in</Link>
      </p>
    </div>
  )
}

export default ResetPasswordPage
