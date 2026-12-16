import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'
import AdminUsersPage from '../AdminUsersPage'

const deactivateMock = vi.fn().mockResolvedValue(undefined)

vi.mock('../../services/adminUserApi', () => ({
  adminUserApi: {
    getUsers: vi.fn().mockResolvedValue([
      {
        id: 2,
        username: 'alice',
        email: 'alice@example.com',
        currency: 'USD',
        role: 'USER',
        active: true,
        createdAt: '2026-08-01T00:00:00Z',
      },
    ]),
    deactivateUser: (...args: unknown[]) => deactivateMock(...args),
    updateUser: vi.fn(),
    eraseUser: vi.fn(),
  },
}))

describe('AdminUsersPage', () => {
  it('renders users and opens an accessible confirmation dialog before deactivating', async () => {
    const user = userEvent.setup()
    render(<AdminUsersPage />)

    expect(await screen.findByText('alice')).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: /deactivate/i }))
    const dialog = screen.getByRole('alertdialog')
    expect(dialog).toBeInTheDocument()

    await user.click(within(dialog).getByRole('button', { name: 'Deactivate' }))
    await waitFor(() => {
      expect(deactivateMock).toHaveBeenCalledWith(2)
    })
  })
})
