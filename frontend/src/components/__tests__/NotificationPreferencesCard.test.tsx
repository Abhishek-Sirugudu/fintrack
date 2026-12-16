import { render, screen, waitFor } from '@testing-library/react'
import { describe, expect, it, vi } from 'vitest'
import NotificationPreferencesCard from '../notifications/NotificationPreferencesCard'

vi.mock('../../services/notificationApi', () => ({
  notificationApi: {
    getPreferences: vi.fn().mockResolvedValue({
      emailAlertsEnabled: true,
      emailOnWarning: true,
      emailOnExceeded: true,
    }),
    updatePreferences: vi.fn(),
  },
}))

describe('NotificationPreferencesCard', () => {
  it('renders email alert preference checkboxes', async () => {
    render(<NotificationPreferencesCard />)

    await waitFor(() => {
      expect(screen.getByLabelText(/enable budget alert emails/i)).toBeChecked()
    })
    expect(screen.getByLabelText(/warning threshold/i)).toBeChecked()
    expect(screen.getByLabelText(/budget is exceeded/i)).toBeChecked()
  })
})
