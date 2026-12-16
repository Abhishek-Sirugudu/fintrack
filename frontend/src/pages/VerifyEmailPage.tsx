import { useEffect, useState } from 'react'
import type { FormEvent } from 'react'
import { CheckCircle2, Mail } from 'lucide-react'
import { Link, useSearchParams } from 'react-router-dom'
import { ApiError } from '../services/apiClient'
import * as authApi from '../services/authApi'

function VerifyEmailPage() {
  const [searchParams] = useSearchParams()
  const queryToken = searchParams.get('token') ?? ''

  const [status, setStatus] = useState<'idle' | 'verifying' | 'verified' | 'error'>(
    queryToken ? 'verifying' : 'idle',
  )
  const [message, setMessage] = useState('')
  const [resendEmail, setResendEmail] = useState('')
  const [resending, setResending] = useState(false)

  useEffect(() => {
    if (!queryToken) {
      return
    }
    let active = true
    authApi
      .verifyEmail(queryToken)
      .then(() => {
        if (active) {
          setStatus('verified')
          setMessage('Your email address has been verified. You can now sign in.')
        }
      })
      .catch((error) => {
        if (active) {
          setStatus('error')
          setMessage(
            error instanceof ApiError
              ? error.message
              : 'This verification link is invalid or expired.',
          )
        }
      })
    return () => {
      active = false
    }
  }, [queryToken])

  const handleResend = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    setResending(true)
    setMessage('')
    try {
      await authApi.resendVerification(resendEmail.trim())
      setStatus('idle')
      setMessage('If your account requires verification, a new email has been sent.')
    } catch (error) {
      setStatus('error')
      setMessage(
        error instanceof ApiError
          ? error.message
          : 'Unable to resend verification email.',
      )
    } finally {
      setResending(false)
    }
  }

  return (
    <div className="auth-card">
      <header className="auth-card__header">
        <p className="eyebrow">Email verification</p>
        <h1>Verify your email</h1>
        <p>Confirm your email address to activate sign-in.</p>
      </header>

      {status === 'verified' && (
        <div className="form-message form-message--success">
          <CheckCircle2 size={17} />
          <span>{message}</span>
        </div>
      )}

      {status === 'error' && message && (
        <div className="form-message form-message--error">{message}</div>
      )}

      {status === 'idle' && message && (
        <div className="form-message form-message--success">{message}</div>
      )}

      {status === 'verifying' && <p>Verifying your email...</p>}

      {status !== 'verified' && (
        <form className="auth-form" onSubmit={handleResend}>
          <label className="form-field">
            <span>Resend verification link</span>
            <span className="form-control">
              <Mail size={18} />
              <input
                type="email"
                value={resendEmail}
                placeholder="you@example.com"
                required
                onChange={(event) => setResendEmail(event.target.value)}
              />
            </span>
          </label>
          <button
            className="button button--primary auth-submit"
            type="submit"
            disabled={resending}
          >
            {resending ? 'Sending...' : 'Resend verification email'}
          </button>
        </form>
      )}

      <p className="auth-card__switch">
        <Link to="/login">Back to sign in</Link>
      </p>
    </div>
  )
}

export default VerifyEmailPage
