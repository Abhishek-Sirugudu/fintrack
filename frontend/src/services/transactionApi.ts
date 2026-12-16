import type {
  FinancialTransaction,
  FinancialTransactionCreateRequest,
  FinancialTransactionUpdateRequest,
  TransactionFilter,
  TransactionPageResponse,
  TransactionSplitsUpdateRequest,
  TransferCreateRequest,
  TransferCreateResponse,
} from '../types/transaction'
import { apiDownload, apiRequest } from './apiClient'

function buildFilterQuery(filter: TransactionFilter) {
  const parameters = new URLSearchParams()

  Object.entries(filter).forEach(([name, value]) => {
    if (value !== undefined && value !== '') {
      parameters.set(name, String(value))
    }
  })

  return parameters.toString()
}

export const transactionApi = {
  getTransactions(filter: TransactionFilter = {}) {
    const query = buildFilterQuery(filter)

    return apiRequest<TransactionPageResponse>(
      `/api/v1/transactions${query ? `?${query}` : ''}`,
    )
  },

  exportTransactionsCsv(filter: TransactionFilter = {}) {
    const query = buildFilterQuery({
      ...filter,
      page: undefined,
      size: undefined,
    })

    return apiDownload(
      `/api/v1/transactions/export${query ? `?${query}` : ''}`,
      'transactions.csv',
    )
  },

  getTransaction(transactionId: number) {
    return apiRequest<FinancialTransaction>(
      `/api/v1/transactions/${transactionId}`,
    )
  },

  createTransaction(
    request: FinancialTransactionCreateRequest,
    idempotencyKey: string,
  ) {
    return apiRequest<FinancialTransaction>('/api/v1/transactions', {
      method: 'POST',
      headers: {
        'Idempotency-Key': idempotencyKey,
      },
      body: JSON.stringify(request),
    })
  },

  createTransfer(request: TransferCreateRequest) {
    return apiRequest<TransferCreateResponse>('/api/v1/transactions/transfers', {
      method: 'POST',
      body: JSON.stringify(request),
    })
  },

  updateSplits(
    transactionId: number,
    request: TransactionSplitsUpdateRequest,
  ) {
    return apiRequest<FinancialTransaction>(
      `/api/v1/transactions/${transactionId}/splits`,
      {
        method: 'PUT',
        body: JSON.stringify(request),
      },
    )
  },

  updateTransaction(
    transactionId: number,
    request: FinancialTransactionUpdateRequest,
  ) {
    return apiRequest<FinancialTransaction>(
      `/api/v1/transactions/${transactionId}`,
      {
        method: 'PUT',
        body: JSON.stringify(request),
      },
    )
  },

  deleteTransaction(transactionId: number, version: number) {
    return apiRequest<void>(
      `/api/v1/transactions/${transactionId}?version=${version}`,
      {
        method: 'DELETE',
      },
    )
  },

  retryTransaction(transactionId: number) {
    return apiRequest<FinancialTransaction>(
      `/api/v1/transactions/${transactionId}/retry`,
      {
        method: 'POST',
      },
    )
  },

  overrideCategory(
    transactionId: number,
    categoryId: number,
    version: number,
  ) {
    return apiRequest<FinancialTransaction>(
      `/api/v1/transactions/${transactionId}/category`,
      {
        method: 'PATCH',
        body: JSON.stringify({ categoryId, version }),
      },
    )
  },
}