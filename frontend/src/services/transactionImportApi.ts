import type {
  TransactionImport,
  TransactionImportPageResponse,
} from '../types/transactionImport'
import { apiDownload, apiRequest } from './apiClient'

export const transactionImportApi = {
  getImports(page = 0, size = 10) {
    return apiRequest<TransactionImportPageResponse>(
      `/api/v1/imports?page=${page}&size=${size}`,
    )
  },
  submitImport(accountId: number, file: File, confirmDuplicate = false) {
    const formData = new FormData()
    formData.append('file', file)

    const params = new URLSearchParams({ accountId: String(accountId) })
    if (confirmDuplicate) {
      params.set('confirmDuplicate', 'true')
    }

    return apiRequest<TransactionImport>(
      `/api/v1/imports?${params.toString()}`,
      {
        method: 'POST',
        body: formData,
      },
    )
  },

  getImport(importId: number) {
    return apiRequest<TransactionImport>(
      `/api/v1/imports/${importId}`,
    )
  },

  getRejectedOutput(importId: number) {
    return apiDownload(
      `/api/v1/imports/${importId}/rejected-output`,
      `transaction-import-${importId}-rejected.csv`,
    )
  },

  retryImport(importId: number) {
    return apiRequest<TransactionImport>(`/api/v1/imports/${importId}/retry`, {
      method: 'POST',
    })
  },

  undoImport(importId: number) {
    return apiRequest<TransactionImport>(`/api/v1/imports/${importId}/undo`, {
      method: 'POST',
    })
  },
}