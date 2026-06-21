import { defineStore } from 'pinia'
import { computed, reactive, ref } from 'vue'
import { conversationApi } from '@/api/conversation.api'
import { messageApi, type SendMessagePayload } from '@/api/message.api'
import { errorMessage } from '@/api/http'
import { useAuthStore } from './auth.store'
import { useUserStore } from './user.store'
import { useNotificationStore } from './notification.store'
import { conversationTitle, messagePreview } from '@/utils/conversation'
import type { Conversation, Message, MessageType } from '@/types'

/** A message plus local-only optimistic metadata. */
export interface ChatMessage extends Message {
  _clientId?: string
  _status?: 'sending' | 'sent' | 'failed'
}

interface PageMeta {
  hasMore: boolean
  nextCursor: number | null
  loading: boolean
  loaded: boolean
}

const TYPING_TTL = 5000

export const useChatStore = defineStore('chat', () => {
  const conversations = ref<Conversation[]>([])
  const activeId = ref<string | null>(null)
  const loadingConversations = ref(false)
  const replyTarget = ref<Message | null>(null)
  const hasMoreConversations = ref(true)

  const messages = reactive<Record<string, ChatMessage[]>>({})
  const meta = reactive<Record<string, PageMeta>>({})
  const typing = reactive<Record<string, string[]>>({}) // convId -> userIds currently typing
  const typingTimers = new Map<string, ReturnType<typeof setTimeout>>()

  const activeConversation = computed(() =>
    conversations.value.find((c) => c.id === activeId.value) ?? null,
  )
  const activeMessages = computed<ChatMessage[]>(() =>
    activeId.value ? (messages[activeId.value] ?? []) : [],
  )
  const totalUnread = computed(() =>
    conversations.value.reduce((sum, c) => sum + (c.unreadCount || 0), 0),
  )

  function upsertConversation(conv: Conversation) {
    const idx = conversations.value.findIndex((c) => c.id === conv.id)
    if (idx >= 0) conversations.value[idx] = conv
    else conversations.value.push(conv)
    cacheMembers(conv)
    sortConversations()
  }

  function cacheMembers(conv: Conversation) {
    const userStore = useUserStore()
    userStore.cache(
      conv.members.map((m) => ({
        id: m.userId,
        username: m.username ?? '',
        displayName: m.displayName ?? '',
        profilePicture: m.profilePicture,
      })),
    )
  }

  function sortConversations() {
    conversations.value.sort((a, b) => {
      const ta = a.lastMessage?.createdAt ?? a.createdAt
      const tb = b.lastMessage?.createdAt ?? b.createdAt
      return tb.localeCompare(ta)
    })
  }

  const CONV_PAGE_SIZE = 50

  async function loadConversations() {
    loadingConversations.value = true
    try {
      const page = await conversationApi.list(0, CONV_PAGE_SIZE)
      conversations.value = page
      hasMoreConversations.value = page.length === CONV_PAGE_SIZE
      conversations.value.forEach(cacheMembers)
      sortConversations()
      const userStore = useUserStore()
      userStore.loadPresence(conversations.value.flatMap((c) => c.members.map((m) => m.userId)))
    } catch (err) {
      useNotificationStore().error(errorMessage(err, 'Could not load conversations.'))
    } finally {
      loadingConversations.value = false
    }
  }

  async function loadMoreConversations() {
    if (!hasMoreConversations.value || loadingConversations.value) return
    loadingConversations.value = true
    try {
      const nextPage = Math.floor(conversations.value.length / CONV_PAGE_SIZE)
      const page = await conversationApi.list(nextPage, CONV_PAGE_SIZE)
      const known = new Set(conversations.value.map((c) => c.id))
      conversations.value.push(...page.filter((c) => !known.has(c.id)))
      hasMoreConversations.value = page.length === CONV_PAGE_SIZE
      conversations.value.forEach(cacheMembers)
      sortConversations()
    } finally {
      loadingConversations.value = false
    }
  }

  async function openConversation(id: string) {
    activeId.value = id
    if (!meta[id]?.loaded) {
      await loadHistory(id)
    }
    markRead(id)
  }

  async function loadHistory(id: string) {
    meta[id] = meta[id] ?? { hasMore: false, nextCursor: null, loading: false, loaded: false }
    if (meta[id].loading) return
    meta[id].loading = true
    try {
      const page = await messageApi.history(id, null)
      messages[id] = [...page.items].reverse() // API: newest-first -> store ascending
      meta[id] = { hasMore: page.hasMore, nextCursor: page.nextCursor, loading: false, loaded: true }
    } catch (err) {
      meta[id].loading = false
      useNotificationStore().error(errorMessage(err, 'Could not load messages.'))
    }
  }

  /** Fetch one older page; returns true if anything was prepended (for scroll anchoring). */
  async function loadOlder(id: string): Promise<boolean> {
    const m = meta[id]
    if (!m || !m.hasMore || m.loading) return false
    m.loading = true
    try {
      const page = await messageApi.history(id, m.nextCursor)
      const older = [...page.items].reverse()
      messages[id] = [...older, ...(messages[id] ?? [])]
      meta[id] = { hasMore: page.hasMore, nextCursor: page.nextCursor, loading: false, loaded: true }
      return older.length > 0
    } catch {
      m.loading = false
      return false
    }
  }

  async function sendMessage(opts: {
    type?: MessageType
    content?: string
    replyToId?: number | null
    attachmentIds?: string[]
  }) {
    const id = activeId.value
    if (!id) return
    const auth = useAuthStore()
    const clientId = crypto.randomUUID()
    const type = opts.type ?? 'TEXT'

    const optimistic: ChatMessage = {
      id: -Date.now(),
      conversationId: id,
      senderId: auth.user!.id,
      type,
      content: opts.content ?? null,
      replyToId: opts.replyToId ?? null,
      replyTo: null,
      attachments: [],
      createdAt: new Date().toISOString(),
      editedAt: null,
      deletedAt: null,
      _clientId: clientId,
      _status: 'sending',
    }
    ;(messages[id] ??= []).push(optimistic)
    replyTarget.value = null

    const payload: SendMessagePayload = {
      clientMessageId: clientId,
      type,
      content: opts.content,
      replyToId: opts.replyToId ?? null,
      attachmentIds: opts.attachmentIds ?? [],
    }
    try {
      const saved = await messageApi.send(id, payload)
      replaceOptimistic(id, clientId, saved)
      touchLastMessage(saved)
    } catch (err) {
      const list = messages[id]
      const temp = list?.find((m) => m._clientId === clientId)
      if (temp) temp._status = 'failed'
      useNotificationStore().error(errorMessage(err, 'Message failed to send.'))
    }
  }

  function replaceOptimistic(convId: string, clientId: string, saved: Message) {
    const list = messages[convId]
    if (!list) return
    const idx = list.findIndex((m) => m._clientId === clientId)
    const already = list.some((m) => m.id === saved.id && m._clientId === undefined)
    if (idx >= 0) {
      if (already) list.splice(idx, 1)
      else list[idx] = { ...saved, _status: 'sent' }
    } else if (!already) {
      list.push({ ...saved, _status: 'sent' })
    }
  }

  async function editMessage(messageId: number, content: string) {
    try {
      const updated = await messageApi.edit(messageId, content)
      applyEdited(updated.conversationId, updated.id, updated.content, updated.editedAt)
    } catch (err) {
      useNotificationStore().error(errorMessage(err, 'Could not edit message.'))
    }
  }

  async function deleteMessage(messageId: number, conversationId: string) {
    try {
      await messageApi.remove(messageId)
      applyDeleted(conversationId, messageId, new Date().toISOString())
    } catch (err) {
      useNotificationStore().error(errorMessage(err, 'Could not delete message.'))
    }
  }

  function markRead(id: string) {
    const list = messages[id]
    const conv = conversations.value.find((c) => c.id === id)
    if (conv) conv.unreadCount = 0
    const last = list?.[list.length - 1]
    if (last && last.id > 0) {
      conversationApi.markRead(id, last.id).catch(() => undefined)
      const auth = useAuthStore()
      const me = conv?.members.find((m) => m.userId === auth.user?.id)
      void me
    }
  }

  // ----------------------------- WS apply --------------------------------

  function applyMessageSent(message: Message) {
    const list = (messages[message.conversationId] ??= [])
    if (list.some((m) => m.id === message.id)) return // de-dupe (own echo / retries)
    // Replace our optimistic copy if the REST response hasn't yet.
    list.push({ ...message, _status: 'sent' })
    touchLastMessage(message)

    const auth = useAuthStore()
    const isMine = message.senderId === auth.user?.id
    const isActive = activeId.value === message.conversationId
    const conv = conversations.value.find((c) => c.id === message.conversationId)
    if (isActive && document.visibilityState === 'visible') {
      markRead(message.conversationId)
    } else if (!isMine && conv) {
      conv.unreadCount = (conv.unreadCount || 0) + 1
    }
    // Desktop notification for incoming messages (only fires when tab is backgrounded).
    if (!isMine && conv && !conv.muted && message.type !== 'SYSTEM') {
      useNotificationStore().desktop(conversationTitle(conv, auth.user?.id), messagePreview(message))
    }
  }

  function applyEdited(convId: string, id: number, content: string | null, editedAt: string | null) {
    const msg = messages[convId]?.find((m) => m.id === id)
    if (msg) {
      msg.content = content
      msg.editedAt = editedAt
    }
  }

  function applyDeleted(convId: string, id: number, deletedAt: string) {
    const msg = messages[convId]?.find((m) => m.id === id)
    if (msg) {
      msg.deletedAt = deletedAt
      msg.content = null
      msg.attachments = []
    }
  }

  function applyRead(convId: string, userId: string, lastReadMessageId: number) {
    const conv = conversations.value.find((c) => c.id === convId)
    const member = conv?.members.find((m) => m.userId === userId)
    if (member) {
      // store the watermark on a local field for read-receipt rendering
      ;(member as unknown as { lastReadMessageId?: number }).lastReadMessageId = lastReadMessageId
    }
  }

  function applyDelivered(convId: string, userId: string, lastDeliveredMessageId: number) {
    const conv = conversations.value.find((c) => c.id === convId)
    const member = conv?.members.find((m) => m.userId === userId)
    if (member) {
      ;(member as unknown as { lastDeliveredMessageId?: number }).lastDeliveredMessageId =
        lastDeliveredMessageId
    }
  }

  function setReplyTarget(message: Message) {
    replyTarget.value = message
  }
  function clearReplyTarget() {
    replyTarget.value = null
  }

  function applyTyping(convId: string, userId: string, isTyping: boolean) {
    const key = `${convId}:${userId}`
    const existing = typingTimers.get(key)
    if (existing) clearTimeout(existing)

    const current = (typing[convId] ??= [])
    if (isTyping) {
      if (!current.includes(userId)) current.push(userId)
      typingTimers.set(
        key,
        setTimeout(() => removeTyping(convId, userId), TYPING_TTL),
      )
    } else {
      removeTyping(convId, userId)
    }
  }

  function removeTyping(convId: string, userId: string) {
    const arr = typing[convId]
    if (arr) typing[convId] = arr.filter((u) => u !== userId)
    typingTimers.delete(`${convId}:${userId}`)
  }

  function touchLastMessage(message: Message) {
    const conv = conversations.value.find((c) => c.id === message.conversationId)
    if (conv && (!conv.lastMessage || message.id > conv.lastMessage.id)) {
      conv.lastMessage = message
      sortConversations()
    }
  }

  /** Read watermark of the furthest-read other member (for own-message receipts). */
  function seenWatermark(convId: string): number {
    return otherMemberWatermark(convId, 'lastReadMessageId')
  }

  /** Delivery watermark of the furthest-delivered other member. */
  function deliveredWatermark(convId: string): number {
    return otherMemberWatermark(convId, 'lastDeliveredMessageId')
  }

  function otherMemberWatermark(convId: string, field: 'lastReadMessageId' | 'lastDeliveredMessageId') {
    const auth = useAuthStore()
    const conv = conversations.value.find((c) => c.id === convId)
    if (!conv) return 0
    return conv.members
      .filter((m) => m.userId !== auth.user?.id)
      .reduce((max, m) => Math.max(max, (m as unknown as Record<string, number | undefined>)[field] ?? 0), 0)
  }

  function reset() {
    conversations.value = []
    activeId.value = null
    Object.keys(messages).forEach((k) => delete messages[k])
    Object.keys(meta).forEach((k) => delete meta[k])
    Object.keys(typing).forEach((k) => delete typing[k])
    typingTimers.forEach((t) => clearTimeout(t))
    typingTimers.clear()
  }

  return {
    conversations,
    activeId,
    activeConversation,
    activeMessages,
    loadingConversations,
    hasMoreConversations,
    replyTarget,
    meta,
    typing,
    totalUnread,
    loadConversations,
    loadMoreConversations,
    openConversation,
    loadOlder,
    sendMessage,
    editMessage,
    deleteMessage,
    markRead,
    upsertConversation,
    setReplyTarget,
    clearReplyTarget,
    applyMessageSent,
    applyEdited,
    applyDeleted,
    applyRead,
    applyDelivered,
    applyTyping,
    seenWatermark,
    deliveredWatermark,
    reset,
  }
})
