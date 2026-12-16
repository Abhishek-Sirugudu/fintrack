import type { UserProfile } from '../types/auth'
import { apiRequest } from './apiClient'

export interface AdminUserUpdateRequest {
  username: string
  email: string
  role: 'USER' | 'ADMIN'
}

export const adminUserApi = {
  getUsers() {
    return apiRequest<UserProfile[]>('/api/v1/users')
  },

  updateUser(id: number, request: AdminUserUpdateRequest) {
    return apiRequest<UserProfile>(`/api/v1/users/${id}`, {
      method: 'PUT',
      body: JSON.stringify(request),
    })
  },

  deactivateUser(id: number) {
    return apiRequest<void>(`/api/v1/users/${id}`, {
      method: 'DELETE',
    })
  },

  eraseUser(id: number) {
    return apiRequest<UserProfile>(`/api/v1/users/${id}/erase`, {
      method: 'POST',
    })
  },
}
