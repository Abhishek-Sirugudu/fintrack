import { useEffect, useState } from 'react'
import { Mail } from 'lucide-react'
import { ApiError } from '../../services/apiClient'
import { notificationApi } from '../../services/notificationApi'
import type { NotificationPreference } from '../../types/notification'

function NotificationPreferencesCard() {
  const [preference, setPreference] = useState<NotificationPreference | null>(null)
  const [loading, setLoading] = useState(true)
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [savedMessage, setSavedMessage] = useState<string | null>(null)

  useEffect(() => {
    let active = true
    notificationApi
      .getPreferences()
      .then((res) => {
        if (active) {
          setPreference(res)
          setError(null)
        }
      })
      .catch((err) => {
        if (active) {
          setError(
            err instanceof ApiError
              ? err.message
              : 'Unable to load email alert preferences.',
          )
        }
      })
      .finally(() => {
        if (active) {
          setLoading(false)
        }
      })
    return () => {
      active = false
    }
  }, [])

  async function handleToggle(field: keyof NotificationPreference) {
    if (!preference) {
      return
    }
    const nextPreference: NotificationPreference = {
      ...preference,
      [field]: !preference[field],
    }
    setSaving(true)
    setError(null)
    setSavedMessage(null)
    try {
      const updated = await notificationApi.updatePreferences(nextPreference)
      setPreference(updated)
      setSavedMessage('Email alert preferences updated.')
    } catch (err) {
      setError(
        err instanceof ApiError
          ? err.message
          : 'Unable to save email alert preferences.',
      )
    } finally {
      setSaving(false)
    }
  }

  return (
    <section
      className="content-card"
      aria-label="Email alert preferences"
      style={{ marginTop: '1.5rem' }}
    >
      <header className="content-card__header">
        <div>
          <h2>
            <Mail
              size={18}
              style={{ verticalAlign: 'text-bottom', marginRight: '0.4rem' }}
            />
            Email alert preferences
          </h2>
          <p>Choose which budget alerts are sent to your verified email.</p>
        </div>
      </header>

      <div style={{ padding: '1.25rem' }}>
        {error && (
          <div className="form-message form-message--error" role="alert">
            {error}
          </div>
        )}
        {savedMessage && (
          <div className="form-message form-message--success" role="status">
            {savedMessage}
          </div>
        )}

        {loading || !preference ? (
          <p>Loading preferences…</p>
        ) : (
          <div style={{ display: 'flex', flexDirection: 'column', gap: '0.75rem' }}>
            <label style={{ display: 'flex', alignItems: 'center', gap: '0.5rem' }}>
              <input
                type="checkbox"
                checked={preference.emailAlertsEnabled}
                disabled={saving}
                onChange={() => void handleToggle('emailAlertsEnabled')}
              />
              <span>Enable budget alert emails</span>
            </label>
            <label style={{ display: 'flex', alignItems: 'center', gap: '0.5rem' }}>
              <input
                type="checkbox"
                checked={preference.emailOnWarning}
                disabled={saving || !preference.emailAlertsEnabled}
                onChange={() => void handleToggle('emailOnWarning')}
              />
              <span>Email me when spending reaches warning threshold</span>
            </label>
            <label style={{ display: 'flex', alignItems: 'center', gap: '0.5rem' }}>
              <input
                type="checkbox"
                checked={preference.emailOnExceeded}
                disabled={saving || !preference.emailAlertsEnabled}
                onChange={() => void handleToggle('emailOnExceeded')}
              />
              <span>Email me when a budget is exceeded</span>
            </label>
          </div>
        )}
      </div>
    </section>
  )
}

export default NotificationPreferencesCard
