import { describe, expect, it } from 'vitest'
import type { FinancialAccount } from '../../types/account'
import { summarizeAccountBalances } from '../accountBalances'

function makeAccount(
  overrides: Partial<FinancialAccount>,
): FinancialAccount {
  return {
    id: 1,
    name: 'Checking',
    accountType: 'CHECKING',
    currency: 'USD',
    openingBalance: 0,
    currentBalance: 0,
    status: 'ACTIVE',
    version: 1,
    createdAt: '2026-08-01T00:00:00Z',
    updatedAt: '2026-08-01T00:00:00Z',
    ...overrides,
  }
}

describe('summarizeAccountBalances', () => {
  it('computes assets, liabilities, and net worth without double-counting', () => {
    const accounts: FinancialAccount[] = [
      makeAccount({ id: 1, name: 'Main Checking', accountType: 'CHECKING', currentBalance: 2000 }),
      makeAccount({ id: 2, name: 'Emergency Savings', accountType: 'SAVINGS', currentBalance: 3000 }),
      makeAccount({ id: 3, name: 'Visa Card', accountType: 'CREDIT_CARD', currentBalance: 500 }),
      makeAccount({ id: 4, name: 'Old Closed', accountType: 'CHECKING', currentBalance: 9999, status: 'CLOSED' }),
    ]

    const summary = summarizeAccountBalances(accounts)

    expect(summary.activeCount).toBe(3)
    expect(summary.assets).toBe(5000)
    expect(summary.liabilities).toBe(500)
    expect(summary.netWorth).toBe(4500)
    expect(summary.flaggedAccounts).toHaveLength(0)
  })

  it('flags negative credit card balances and counts them once as liabilities', () => {
    const accounts: FinancialAccount[] = [
      makeAccount({ id: 1, name: 'Checking', accountType: 'CHECKING', currentBalance: 1000 }),
      makeAccount({ id: 2, name: 'Amex', accountType: 'CREDIT_CARD', currentBalance: -250 }),
    ]

    const summary = summarizeAccountBalances(accounts)

    expect(summary.assets).toBe(1000)
    expect(summary.liabilities).toBe(250)
    expect(summary.netWorth).toBe(750)
    expect(summary.flaggedAccounts).toHaveLength(1)
    expect(summary.flaggedAccounts[0].accountName).toBe('Amex')
  })
})
