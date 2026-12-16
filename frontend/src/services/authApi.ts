import type {
  AuthResponse,
  ChangePasswordRequest,
  LoginRequest,
  RegisterRequest,
  TotpSetupResponse,
  UpdateProfileRequest,
  UserProfile,
} from '../types/auth'
import { apiRequest } from './apiClient'

export function login(request: LoginRequest) {
  return apiRequest<AuthResponse>(
    '/api/v1/auth/login',
    {
      method: 'POST',
      body: JSON.stringify(request),
    },
    false,
  )
}

export function register(request: RegisterRequest) {
  return apiRequest<void>(
    '/api/v1/auth/register',
    {
      method: 'POST',
      body: JSON.stringify(request),
    },
    false,
  )
}

export function getCurrentUser() {
  return apiRequest<UserProfile>('/api/v1/users/me')
}

export function updateCurrentUser(request: UpdateProfileRequest) {
  return apiRequest<UserProfile>('/api/v1/users/me', {
    method: 'PUT',
    body: JSON.stringify(request),
  })
}

export function logout(refreshToken: string) {
  return apiRequest<void>(
    '/api/v1/auth/logout',
    {
      method: 'POST',
      body: JSON.stringify({ refreshToken }),
    },
    false,
  )
}

export function logoutEverywhere() {
  return apiRequest<void>('/api/v1/auth/logout-all', {
    method: 'POST',
  })
}

export function changePassword(request: ChangePasswordRequest) {
  return apiRequest<void>('/api/v1/auth/change-password', {
    method: 'POST',
    body: JSON.stringify(request),
  })
}

export function forgotPassword(email: string) {
  return apiRequest<void>(
    '/api/v1/auth/forgot-password',
    {
      method: 'POST',
      body: JSON.stringify({ email }),
    },
    false,
  )
}

export function resetPassword(token: string, newPassword: string) {
  return apiRequest<void>(
    '/api/v1/auth/reset-password',
    {
      method: 'POST',
      body: JSON.stringify({ token, newPassword }),
    },
    false,
  )
}

export function verifyEmail(token: string) {
  return apiRequest<void>(
    '/api/v1/auth/verify-email',
    {
      method: 'POST',
      body: JSON.stringify({ token }),
    },
    false,
  )
}

export function resendVerification(email: string) {
  return apiRequest<void>(
    '/api/v1/auth/resend-verification',
    {
      method: 'POST',
      body: JSON.stringify({ email }),
    },
    false,
  )
}

export function setupTotp() {
  return apiRequest<TotpSetupResponse>('/api/v1/auth/totp/setup', {
    method: 'POST',
  })
}

export function enableTotp(code: string) {
  return apiRequest<void>('/api/v1/auth/totp/enable', {
    method: 'POST',
    body: JSON.stringify({ code }),
  })
}

export function disableTotp(password: string, code?: string) {
  return apiRequest<void>('/api-v1/auth/totp/disable'.replace('/api-v1', '/api/v1'), {
    method: 'POST',
    body: JSON.stringify({ password, code: code || undefined }),
  })
}