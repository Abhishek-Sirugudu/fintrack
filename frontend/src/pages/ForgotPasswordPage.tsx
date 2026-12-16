import { useState } from 'react'
import type { FormEvent } from 'react'
import { ArrowRight, Mail } from 'lucide-react'
import { Link } from 'react-router-dom'
import { ApiError } from '../services/apiClient'
import * as authApi from '../services/authApi'

function ForgotPasswordPage() {
  const [email, setEmail] = useState('')
  const [submitted, setSubmitted] = useState(false)
  const [errorMessage, setErrorMessage] = useState('')
  const [submitting, setSubmitting] = useState(false)

  const handleSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    setErrorMessage('')
    setSubmitting(true)

    try {
      await authApi.forgotPassword(email.trim())
      setSubmitted(true)
    } catch (error) {
      setErrorMessage(
        error instanceof ApiError
          ? error.message
          : 'Unable to request a password reset right now.',
      )
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <div className="auth-card">
      <header className="auth-card__header">
        <p className="eyebrow">Account recovery</p>
        <h1>Reset your password</h1>
        <p>Enter your email address and we will send a single-use reset link.</p>
      </header>

      {submitted && (
        <div className="form-message form-message--success">
          If an account exists for that email, a password reset link has been sent.
        </div>
      )}

      {errorMessage && (
        <div className="form-message form-message--error">{errorMessage}</div>
      )}

      <form className="auth-form" onSubmit={handleSubmit}>
        <label className="form-field">
          <span>Email address</span>
          <span className="form-control">
            <Mail size={18} />
            <input
              type="email"
              name="email"
              autoComplete="email"
              value={email}
              required
              onChange={(event) => setEmail(event.target.value)}
            />
          </span>
        </label>

        <button
          className="button button--primary auth-submit"
          type="submit"
          disabled={submitting}
        >
          {submitting ? 'Sending...' : 'Send reset link'}
          {!submitting && <ArrowRight size={18} />}
        </button>
      </form>

      <p className="auth-card__switch">
        Remembered your password? <Link to="/login">Back to sign in</Link>
      </p>
    </div>
  )
}

export default ForgotPasswordPage
