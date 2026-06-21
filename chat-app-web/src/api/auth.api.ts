import { http } from './http'
import type { AuthResponse } from '@/types'

export interface RegisterPayload {
  email: string
  username: string
  displayName: string
  password: string
}

export const authApi = {
  register: (payload: RegisterPayload) =>
    http.post<AuthResponse>('/auth/register', payload).then((r) => r.data),

  login: (identifier: string, password: string) =>
    http.post<AuthResponse>('/auth/login', { identifier, password }).then((r) => r.data),

  refresh: (refreshToken: string) =>
    http.post<AuthResponse>('/auth/refresh', { refreshToken }).then((r) => r.data),

  logout: (refreshToken: string) => http.post('/auth/logout', { refreshToken }).then(() => undefined),

  verifyEmail: (token: string) => http.post('/auth/verify-email', { token }).then(() => undefined),

  forgotPassword: (email: string) => http.post('/auth/forgot-password', { email }).then(() => undefined),

  resetPassword: (token: string, password: string) =>
    http.post('/auth/reset-password', { token, password }).then(() => undefined),
}
