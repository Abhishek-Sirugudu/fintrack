import { render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { describe, expect, it, vi } from 'vitest'
import DashboardPage from '../DashboardPage'

vi.mock('../../auth/useAuth', () => ({
  useAuth: () => ({
    user: { id: 1, username: 'alice', email: 'alice@example.com', currency: 'USD', role: 'USER', createdAt: '2026-08-01T00:00:00Z' },
  }),
}))

vi.mock('../../services/accountApi', () => ({
  accountApi: {
    getAllAccounts: vi.fn().mockResolvedValue([
      {
        id: 1,
        name: 'Checking',
        accountType: 'CHECKING',
        currency: 'USD',
        openingBalance: 1000,
        currentBalance: 1500,
        status: 'ACTIVE',
        version: 1,
        createdAt: '2026-08-01T00:00:00Z',
        updatedAt: '2026-08-01T00:00:00Z',
      },
      {
        id: 2,
        name: 'Credit Card',
        accountType: 'CREDIT_CARD',
        currency: 'USD',
        openingBalance: 300,
        currentBalance: 300,
        status: 'ACTIVE',
        version: 1,
        createdAt: '2026-08-01T00:00:00Z',
        updatedAt: '2026-08-01T00:00:00Z',
      },
    ]),
  },
}))

vi.mock('../../services/transactionApi', () => ({
  transactionApi: {
    getTransactions: vi.fn().mockResolvedValue({ content: [], page: 0, size: 5, totalElements: 0, totalPages: 0, first: true, last: true }),
  },
}))

vi.mock('../../services/summaryApi', () => ({
  summaryApi: {
    getCashFlow: vi.fn().mockResolvedValue({ month: '2026-12', currency: 'USD', income: 3000, expenses: 1200, netCashFlow: 1800 }),
    getSpendingByCategory: vi.fn().mockResolvedValue({ month: '2026-12', currency: 'USD', categories: [] }),
    getSpendingByAccount: vi.fn().mockResolvedValue({ month: '2026-12', currency: 'USD', accounts: [] }),
    getBudgetUsage: vi.fn().mockResolvedValue({ month: '2026-12', currency: 'USD', budgets: [] }),
  },
}))

describe('DashboardPage', () => {
  it('renders Net worth, Assets, and Liabilities summary cards', async () => {
    render(
      <MemoryRouter>
        <DashboardPage />
      </MemoryRouter>,
    )

    await waitFor(() => {
      expect(screen.getByText('Net worth')).toBeInTheDocument()
    })

    expect(screen.getByText('Assets')).toBeInTheDocument()
    expect(screen.getByText('Liabilities')).toBeInTheDocument()
    expect(screen.getAllByText('$1,200.00').length).toBeGreaterThanOrEqual(1)
  })
})
