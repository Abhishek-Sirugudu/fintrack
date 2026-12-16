import type {
  FinancialAccount,
  FinancialAccountCreateRequest,
  FinancialAccountUpdateRequest,
  PageResponse,
} from '../types/account'
import { apiRequest } from './apiClient'

export const accountApi = {
  getAccounts(page = 0, size = 10, query?: string) {
    const params = new URLSearchParams({
      page: String(page),
      size: String(size),
    })
    if (query && query.trim()) {
      params.set('q', query.trim())
    }
    return apiRequest<PageResponse<FinancialAccount>>(
      `/api/v1/accounts?${params.toString()}`,
    )
  },

  async getAllAccounts(activeOnly = false): Promise<FinancialAccount[]> {
    const pageSize = 100
    const firstPage = await accountApi.getAccounts(0, pageSize)
    let all = firstPage.content

    if (firstPage.totalPages > 1) {
      const remaining = await Promise.all(
        Array.from({ length: firstPage.totalPages - 1 }, (_, index) =>
          accountApi.getAccounts(index + 1, pageSize),
        ),
      )
      all = [...all, ...remaining.flatMap((p) => p.content)]
    }

    return activeOnly ? all.filter((account) => account.status === 'ACTIVE') : all
  },

  getAccount(accountId: number) {
    return apiRequest<FinancialAccount>(`/api/v1/accounts/${accountId}`)
  },

  createAccount(request: FinancialAccountCreateRequest) {
    return apiRequest<FinancialAccount>('/api/v1/accounts', {
      method: 'POST',
      body: JSON.stringify(request),
    })
  },

  updateAccount(
    accountId: number,
    request: FinancialAccountUpdateRequest,
  ) {
    return apiRequest<FinancialAccount>(
      `/api/v1/accounts/${accountId}`,
      {
        method: 'PUT',
        body: JSON.stringify(request),
      },
    )
  },

  closeAccount(accountId: number) {
    return apiRequest<FinancialAccount>(
      `/api/v1/accounts/${accountId}/close`,
      {
        method: 'PATCH',
      },
    )
  },

  reopenAccount(accountId: number) {
    return apiRequest<FinancialAccount>(
      `/api/v1/accounts/${accountId}/reopen`,
      {
        method: 'PATCH',
      },
    )
  },
}
