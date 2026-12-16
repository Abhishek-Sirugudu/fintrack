import { useState } from 'react'
import {
  CalendarDays,
  CheckCircle2,
  KeyRound,
  LogOut,
  Mail,
  ShieldCheck,
  Smartphone,
  UserRound,
  WalletCards,
} from 'lucide-react'
import type { FormEvent } from 'react'
import { useAuth } from '../auth/useAuth'
import { ApiError } from '../services/apiClient'
import * as authApi from '../services/authApi'
import type { TotpSetupResponse } from '../types/auth'

function formatDate(value: string) {
  return new Intl.DateTimeFormat('en-US', {
    dateStyle: 'long',
  }).format(new Date(value))
}

function ProfilePage() {
  const { user, updateProfile, logout } = useAuth()
  const [email, setEmail] = useState(user?.email ?? '')
  const [isSaving, setIsSaving] = useState(false)
  const [successMessage, setSuccessMessage] = useState('')
  const [errorMessage, setErrorMessage] = useState('')

  const [currentPassword, setCurrentPassword] = useState('')
  const [newPassword, setNewPassword] = useState('')
  const [passwordMessage, setPasswordMessage] = useState('')
  const [passwordError, setPasswordError] = useState('')
  const [changingPassword, setChangingPassword] = useState(false)

  const [totpEnabled, setTotpEnabled] = useState(Boolean(user?.totpEnabled))
  const [totpSetup, setTotpSetup] = useState<TotpSetupResponse | null>(null)
  const [totpCode, setTotpCode] = useState('')
  const [disablePassword, setDisablePassword] = useState('')
  const [totpMessage, setTotpMessage] = useState('')
  const [totpError, setTotpError] = useState('')
  const [totpSubmitting, setTotpSubmitting] = useState(false)

  const [loggingOutAll, setLoggingOutAll] = useState(false)

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setSuccessMessage('')
    setErrorMessage('')
    setIsSaving(true)

    try {
      await updateProfile({ email: email.trim() })
      setSuccessMessage('Your profile email was updated successfully.')
    } catch (error) {
      if (error instanceof ApiError) {
        setErrorMessage(
          error.fieldErrors.email ||
            error.message ||
            'Your profile could not be updated.',
        )
      } else {
        setErrorMessage('Your profile could not be updated.')
      }
    } finally {
      setIsSaving(false)
    }
  }

  async function handleChangePassword(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setPasswordMessage('')
    setPasswordError('')
    setChangingPassword(true)
    try {
      await authApi.changePassword({ currentPassword, newPassword })
      setCurrentPassword('')
      setNewPassword('')
      setPasswordMessage('Password changed. All other sessions have been signed out.')
    } catch (error) {
      setPasswordError(
        error instanceof ApiError ? error.message : 'Unable to change password.',
      )
    } finally {
      setChangingPassword(false)
    }
  }

  async function handleStartTotpSetup() {
    setTotpMessage('')
    setTotpError('')
    setTotpSubmitting(true)
    try {
      const response = await authApi.setupTotp()
      setTotpSetup(response)
    } catch (error) {
      setTotpError(
        error instanceof ApiError ? error.message : 'Unable to start 2FA setup.',
      )
    } finally {
      setTotpSubmitting(false)
    }
  }

  async function handleEnableTotp(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setTotpMessage('')
    setTotpError('')
    setTotpSubmitting(true)
    try {
      await authApi.enableTotp(totpCode.trim())
      setTotpEnabled(true)
      setTotpSetup(null)
      setTotpCode('')
      setTotpMessage('Two-factor authentication is now enabled.')
    } catch (error) {
      setTotpError(
        error instanceof ApiError ? error.message : 'Invalid authenticator code.',
      )
    } finally {
      setTotpSubmitting(false)
    }
  }

  async function handleDisableTotp(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setTotpMessage('')
    setTotpError('')
    setTotpSubmitting(true)
    try {
      await authApi.disableTotp(disablePassword, totpCode.trim() || undefined)
      setTotpEnabled(false)
      setDisablePassword('')
      setTotpCode('')
      setTotpMessage('Two-factor authentication has been disabled.')
    } catch (error) {
      setTotpError(
        error instanceof ApiError ? error.message : 'Unable to disable 2FA.',
      )
    } finally {
      setTotpSubmitting(false)
    }
  }

  async function handleLogoutEverywhere() {
    setLoggingOutAll(true)
    try {
      await authApi.logoutEverywhere()
      await logout()
    } finally {
      setLoggingOutAll(false)
    }
  }

  if (!user) {
    return null
  }

  return (
    <>
      <header className="page-heading">
        <div>
          <p className="eyebrow">Account settings</p>
          <h1>Your profile</h1>
          <p className="page-heading__description">
            Review your FinTrack identity and update your contact email.
          </p>
        </div>
      </header>

      <div className="profile-layout">
        <section className="profile-card profile-card--identity">
          <div className="profile-avatar">
            {user.username.slice(0, 2).toUpperCase()}
          </div>

          <div>
            <p className="profile-card__label">FinTrack member</p>
            <h2>{user.username}</h2>
            <p>{user.email}</p>
          </div>

          <span className="profile-role">
            <ShieldCheck size={16} />
            {user.role}
          </span>
        </section>

        <section className="profile-card">
          <div className="profile-card__header">
            <div>
              <p className="profile-card__label">Profile details</p>
              <h2>Personal information</h2>
            </div>

            <UserRound size={23} />
          </div>

          {successMessage && (
            <div className="form-message form-message--success">
              <CheckCircle2 size={17} />
              <span>{successMessage}</span>
            </div>
          )}

          {errorMessage && (
            <div className="form-message form-message--error">
              {errorMessage}
            </div>
          )}

          <form className="profile-form" onSubmit={handleSubmit}>
            <label className="form-field">
              Username
              <span className="form-control profile-control--read-only">
                <UserRound size={18} />
                <input value={user.username} disabled />
              </span>
              <small>Usernames cannot be changed.</small>
            </label>

            <label className="form-field">
              Email address
              <span className="form-control">
                <Mail size={18} />
                <input
                  type="email"
                  autoComplete="email"
                  required
                  value={email}
                  onChange={(event) => {
                    setEmail(event.target.value)
                    setSuccessMessage('')
                    setErrorMessage('')
                  }}
                />
              </span>
            </label>

            <button
              className="button button--primary profile-submit"
              type="submit"
              disabled={
                isSaving ||
                !email.trim() ||
                email.trim() === user.email
              }
            >
              {isSaving ? 'Saving…' : 'Save email'}
            </button>
          </form>
        </section>

        <section className="profile-card">
          <div className="profile-card__header">
            <div>
              <p className="profile-card__label">Account details</p>
              <h2>FinTrack configuration</h2>
            </div>

            <WalletCards size={23} />
          </div>

          <dl className="profile-details">
            <div>
              <dt>
                <WalletCards size={17} />
                Base currency
              </dt>
              <dd>{user.currency}</dd>
              <small>
                Your base currency is selected during registration and
                cannot be changed.
              </small>
            </div>

            <div>
              <dt>
                <ShieldCheck size={17} />
                Access role
              </dt>
              <dd>{user.role}</dd>
            </div>

            <div>
              <dt>
                <CalendarDays size={17} />
                Member since
              </dt>
              <dd>{formatDate(user.createdAt)}</dd>
            </div>
          </dl>

          <div style={{ marginTop: '1.25rem' }}>
            <button
              className="button button--secondary"
              type="button"
              disabled={loggingOutAll}
              onClick={() => void handleLogoutEverywhere()}
            >
              <LogOut size={16} />
              {loggingOutAll ? 'Signing out…' : 'Log out everywhere'}
            </button>
          </div>
        </section>

        <section className="profile-card">
          <div className="profile-card__header">
            <div>
              <p className="profile-card__label">Security</p>
              <h2>Change password</h2>
            </div>
            <KeyRound size={23} />
          </div>

          {passwordMessage && (
            <div className="form-message form-message--success">
              <CheckCircle2 size={17} />
              <span>{passwordMessage}</span>
            </div>
          )}

          {passwordError && (
            <div className="form-message form-message--error">{passwordError}</div>
          )}

          <form className="profile-form" onSubmit={handleChangePassword}>
            <label className="form-field">
              Current password
              <span className="form-control">
                <input
                  type="password"
                  required
                  value={currentPassword}
                  onChange={(event) => setCurrentPassword(event.target.value)}
                />
              </span>
            </label>

            <label className="form-field">
              New password
              <span className="form-control">
                <input
                  type="password"
                  required
                  minLength={8}
                  maxLength={72}
                  value={newPassword}
                  onChange={(event) => setNewPassword(event.target.value)}
                />
              </span>
            </label>

            <button
              className="button button--primary profile-submit"
              type="submit"
              disabled={changingPassword}
            >
              {changingPassword ? 'Updating…' : 'Update password'}
            </button>
          </form>
        </section>

        <section className="profile-card">
          <div className="profile-card__header">
            <div>
              <p className="profile-card__label">Two-factor authentication</p>
              <h2>Authenticator app (TOTP)</h2>
            </div>
            <Smartphone size={23} />
          </div>

          {totpMessage && (
            <div className="form-message form-message--success">
              <CheckCircle2 size={17} />
              <span>{totpMessage}</span>
            </div>
          )}

          {totpError && (
            <div className="form-message form-message--error">{totpError}</div>
          )}

          {!totpEnabled && !totpSetup && (
            <button
              className="button button--primary"
              type="button"
              disabled={totpSubmitting}
              onClick={() => void handleStartTotpSetup()}
            >
              Set up authenticator app
            </button>
          )}

          {!totpEnabled && totpSetup && (
            <form className="profile-form" onSubmit={handleEnableTotp}>
              <p>
                Add this secret to your authenticator app:{' '}
                <code>{totpSetup.secret}</code>
              </p>
              <label className="form-field">
                6-digit verification code
                <span className="form-control">
                  <input
                    type="text"
                    inputMode="numeric"
                    maxLength={6}
                    required
                    value={totpCode}
                    onChange={(event) => setTotpCode(event.target.value)}
                  />
                </span>
              </label>
              <button
                className="button button--primary profile-submit"
                type="submit"
                disabled={totpSubmitting}
              >
                Enable 2FA
              </button>
            </form>
          )}

          {totpEnabled && (
            <form className="profile-form" onSubmit={handleDisableTotp}>
              <label className="form-field">
                Current password
                <span className="form-control">
                  <input
                    type="password"
                    required
                    value={disablePassword}
                    onChange={(event) => setDisablePassword(event.target.value)}
                  />
                </span>
              </label>
              <label className="form-field">
                Authenticator code
                <span className="form-control">
                  <input
                    type="text"
                    inputMode="numeric"
                    maxLength={6}
                    value={totpCode}
                    onChange={(event) => setTotpCode(event.target.value)}
                  />
                </span>
              </label>
              <button
                className="button button--secondary profile-submit"
                type="submit"
                disabled={totpSubmitting}
              >
                Disable 2FA
              </button>
            </form>
          )}
        </section>
      </div>
    </>
  )
}

export default ProfilePage