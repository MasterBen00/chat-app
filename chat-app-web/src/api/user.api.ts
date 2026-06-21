import { http } from './http'
import type { Me, Page, Presence, User } from '@/types'

export const userApi = {
  me: () => http.get<Me>('/users/me').then((r) => r.data),

  updateProfile: (data: { displayName?: string; username?: string }) =>
    http.patch<Me>('/users/me', data).then((r) => r.data),

  uploadAvatar: (file: File) => {
    const form = new FormData()
    form.append('file', file)
    return http
      .post<Me>('/users/me/avatar', form, { headers: { 'Content-Type': 'multipart/form-data' } })
      .then((r) => r.data)
  },

  profile: (id: string) => http.get<User>(`/users/${id}`).then((r) => r.data),

  search: (q: string, page = 0, size = 20) =>
    http.get<Page<User>>('/users/search', { params: { q, page, size } }).then((r) => r.data),

  block: (id: string) => http.post(`/users/${id}/block`).then(() => undefined),
  unblock: (id: string) => http.delete(`/users/${id}/block`).then(() => undefined),
  blocks: () => http.get<User[]>('/users/me/blocks').then((r) => r.data),

  presence: (userIds: string[]) =>
    http.get<Presence[]>('/presence', { params: { userIds: userIds.join(',') } }).then((r) => r.data),

  changePassword: (currentPassword: string, newPassword: string) =>
    http.post('/users/me/password', { currentPassword, newPassword }).then(() => undefined),

  resendVerification: () =>
    http.post('/users/me/resend-verification').then(() => undefined),
}
