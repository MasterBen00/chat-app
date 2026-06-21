import { http } from './http'
import type { Attachment, Message, MessagePage, MessageType } from '@/types'

export interface SendMessagePayload {
  clientMessageId: string
  type: MessageType
  content?: string
  replyToId?: number | null
  attachmentIds?: string[]
}

export const messageApi = {
  history: (conversationId: string, before?: number | null, limit = 30) =>
    http
      .get<MessagePage>(`/conversations/${conversationId}/messages`, {
        params: { before: before ?? undefined, limit },
      })
      .then((r) => r.data),

  search: (conversationId: string, q: string, before?: number | null, limit = 30) =>
    http
      .get<MessagePage>(`/conversations/${conversationId}/messages/search`, {
        params: { q, before: before ?? undefined, limit },
      })
      .then((r) => r.data),

  searchAll: (q: string, before?: number | null, limit = 20) =>
    http
      .get<MessagePage>('/messages/search', { params: { q, before: before ?? undefined, limit } })
      .then((r) => r.data),

  send: (conversationId: string, payload: SendMessagePayload) =>
    http.post<Message>(`/conversations/${conversationId}/messages`, payload).then((r) => r.data),

  edit: (messageId: number, content: string) =>
    http.patch<Message>(`/messages/${messageId}`, { content }).then((r) => r.data),

  remove: (messageId: number) => http.delete(`/messages/${messageId}`).then(() => undefined),

  upload: (file: File) => {
    const form = new FormData()
    form.append('file', file)
    return http
      .post<Attachment>('/attachments', form, { headers: { 'Content-Type': 'multipart/form-data' } })
      .then((r) => r.data)
  },
}
