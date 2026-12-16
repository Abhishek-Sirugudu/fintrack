import type { AccountType, FinancialAccount } from '../types/account'

export interface NegativeBalanceFlag {
  accountId: number
  accountName: string
  accountType: AccountType
  currentBalance: number
  message: string
}

export interface AccountBalanceSummary {
  activeCount: number
  assets: number
  liabilities: number
  netWorth: number
  flaggedAccounts: NegativeBalanceFlag[]
}

export function isLiabilityAccountType(accountType: AccountType): boolean {
  return accountType === 'CREDIT_CARD'
}

export function summarizeAccountBalances(
  accounts: FinancialAccount[],
): AccountBalanceSummary {
  const activeAccounts = accounts.filter(
    (account) => account.status === 'ACTIVE',
  )

  let assets = 0
  let liabilities = 0
  const flaggedAccounts: NegativeBalanceFlag[] = []

  for (const account of activeAccounts) {
    const balance = Number(account.currentBalance)
    if (Number.isNaN(balance)) {
      continue
    }

    if (isLiabilityAccountType(account.accountType)) {
      if (balance < 0) {
        liabilities += Math.abs(balance)
        flaggedAccounts.push({
          accountId: account.id,
          accountName: account.name,
          accountType: account.accountType,
          currentBalance: balance,
          message:
            'Negative credit card balance is counted once as a liability.',
        })
      } else {
        liabilities += balance
      }
    } else {
      assets += balance
      if (balance < 0) {
        flaggedAccounts.push({
          accountId: account.id,
          accountName: account.name,
          accountType: account.accountType,
          currentBalance: balance,
          message:
            'Negative balance on asset account reduces net worth once.',
        })
      }
    }
  }

  return {
    activeCount: activeAccounts.length,
    assets,
    liabilities,
    netWorth: assets - liabilities,
    flaggedAccounts,
  }
}
