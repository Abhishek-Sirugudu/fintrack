import { render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { describe, expect, it, vi } from 'vitest'
import ImportsPage from '../ImportsPage'

const getImportMock = vi.fn().mockResolvedValue({
  id: 42,
  accountId: 1,
  accountName: 'Checking',
  originalFileName: 'demo.csv',
  status: 'COMPLETED',
  totalRows: 5,
  processedRows: 5,
  successfulRows: 5,
  skippedRows: 0,
  failedRows: 0,
  rejectedOutputAvailable: false,
  createdAt: '2026-08-01T00:00:00Z',
  completedAt: '2026-08-01T00:01:00Z',
  failureSummary: null,
})

vi.mock('../../services/accountApi', () => ({
  accountApi: {
    getAllAccounts: vi.fn().mockResolvedValue([]),
  },
}))

vi.mock('../../services/transactionImportApi', () => ({
  transactionImportApi: {
    getImports: vi.fn().mockResolvedValue({ content: [], page: 0, size: 10, totalElements: 0, totalPages: 0, first: true, last: true }),
    getImport: (...args: unknown[]) => getImportMock(...args),
  },
}))

describe('ImportsPage', () => {
  it('loads tracked import from URL importId query parameter', async () => {
    render(
      <MemoryRouter initialEntries={['/imports?importId=42']}>
        <ImportsPage />
      </MemoryRouter>,
    )

    await waitFor(() => {
      expect(getImportMock).toHaveBeenCalledWith(42)
    })

    expect(await screen.findByText('demo.csv')).toBeInTheDocument()
  })
})
