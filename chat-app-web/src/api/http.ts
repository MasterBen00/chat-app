import axios, { AxiosError, type InternalAxiosRequestConfig } from 'axios'
import type { ApiError } from '@/types'

const BASE_URL = import.meta.env.VITE_API_BASE ?? '/api/v1'

export const http = axios.create({
  baseURL: BASE_URL,
  headers: { 'Content-Type': 'application/json' },
})

// --- Token + handler wiring (set by the auth store to avoid circular imports) ---

let accessToken: string | null = null
let refreshHandler: (() => Promise<string>) | null = null
let logoutHandler: (() => void) | null = null

export function setAccessToken(token: string | null) {
  accessToken = token
}
export function setRefreshHandler(fn: () => Promise<string>) {
  refreshHandler = fn
}
export function setLogoutHandler(fn: () => void) {
  logoutHandler = fn
}

http.interceptors.request.use((config) => {
  if (accessToken) {
    config.headers.Authorization = `Bearer ${accessToken}`
  }
  return config
})

// Single-flight refresh: concurrent 401s share one refresh round-trip.
let refreshing: Promise<string> | null = null

http.interceptors.response.use(
  (response) => response,
  async (error: AxiosError<ApiError>) => {
    const original = error.config as (InternalAxiosRequestConfig & { _retry?: boolean }) | undefined
    const status = error.response?.status
    const isAuthCall = original?.url?.includes('/auth/')

    if (status === 401 && original && !original._retry && !isAuthCall && refreshHandler) {
      original._retry = true
      try {
        refreshing ??= refreshHandler().finally(() => {
          refreshing = null
        })
        const fresh = await refreshing
        original.headers.Authorization = `Bearer ${fresh}`
        return http(original)
      } catch (refreshError) {
        logoutHandler?.()
        return Promise.reject(refreshError)
      }
    }
    return Promise.reject(error)
  },
)

/** Extract a human-readable message from an Axios error. */
export function errorMessage(err: unknown, fallback = 'Something went wrong.'): string {
  if (axios.isAxiosError(err)) {
    const data = err.response?.data as ApiError | undefined
    if (data?.fieldErrors?.length) {
      return data.fieldErrors.map((f) => f.message).join(' ')
    }
    return data?.message ?? err.message ?? fallback
  }
  return fallback
}
