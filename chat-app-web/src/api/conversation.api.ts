import { http } from './http'
import type { Conversation } from '@/types'

export const conversationApi = {
  list: (page = 0, size = 50) =>
    http.get<Conversation[]>('/conversations', { params: { page, size } }).then((r) => r.data),

  get: (id: string) => http.get<Conversation>(`/conversations/${id}`).then((r) => r.data),

  createDirect: (userId: string) =>
    http.post<Conversation>('/conversations/direct', { userId }).then((r) => r.data),

  createGroup: (name: string, memberIds: string[], description?: string) =>
    http
      .post<Conversation>('/conversations/group', { name, memberIds, description })
      .then((r) => r.data),

  update: (id: string, data: { name?: string; description?: string }) =>
    http.patch<Conversation>(`/conversations/${id}`, data).then((r) => r.data),

  updateAvatar: (id: string, file: File) => {
    const form = new FormData()
    form.append('file', file)
    return http
      .post<Conversation>(`/conversations/${id}/avatar`, form, {
        headers: { 'Content-Type': 'multipart/form-data' },
      })
      .then((r) => r.data)
  },

  addMembers: (id: string, userIds: string[]) =>
    http.post<Conversation>(`/conversations/${id}/members`, { userIds }).then((r) => r.data),

  removeMember: (id: string, userId: string) =>
    http.delete(`/conversations/${id}/members/${userId}`).then(() => undefined),

  leave: (id: string) => http.post(`/conversations/${id}/leave`).then(() => undefined),

  markRead: (id: string, messageId: number) =>
    http.post(`/conversations/${id}/read`, { messageId }).then(() => undefined),

  setMuted: (id: string, muted: boolean) =>
    http.post<Conversation>(`/conversations/${id}/mute`, { muted }).then((r) => r.data),
}
