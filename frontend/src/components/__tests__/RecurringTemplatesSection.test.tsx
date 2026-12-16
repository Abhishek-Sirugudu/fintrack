import { render, screen, waitFor } from '@testing-library/react'
import { describe, expect, it, vi } from 'vitest'
import RecurringTemplatesSection from '../budgets/RecurringTemplatesSection'

vi.mock('../../services/budgetApi', () => ({
  budgetApi: {
    getTemplates: vi.fn().mockResolvedValue([
      {
        id: 11,
        categoryId: 2,
        categoryName: 'Groceries',
        amount: 500,
        warningThresholdPercentage: 80,
        startMonth: '2026-12',
        endMonth: null,
        active: true,
        version: 0,
        createdAt: '2026-12-01T00:00:00Z',
        updatedAt: '2026-12-01T00:00:00Z',
      },
    ]),
  },
}))

describe('RecurringTemplatesSection', () => {
  it('renders recurring budget templates', async () => {
    render(
      <RecurringTemplatesSection
        categories={[{ id: 2, name: 'Groceries' }]}
        selectedMonth="2026-12"
        currency="USD"
        onTemplateApplied={vi.fn()}
      />,
    )

    await waitFor(() => {
      expect(screen.getByText('$500.00')).toBeInTheDocument()
    })
    expect(screen.getByText('2026-12')).toBeInTheDocument()
  })
})
