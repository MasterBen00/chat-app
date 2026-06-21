import { ref } from 'vue'
import { Client, type IMessage, type StompSubscription } from '@stomp/stompjs'
import SockJS from 'sockjs-client'
import { useAuthStore } from '@/stores/auth.store'
import { useChatStore } from '@/stores/chat.store'
import { useUserStore } from '@/stores/user.store'
import type { CallSignal, Message, Presence, WsEvent } from '@/types'

const WS_URL = import.meta.env.VITE_WS_URL ?? `${window.location.origin}/ws`
const MAX_BACKOFF = 30_000

// Module-singleton so the whole app shares one connection.
let client: Client | null = null
const connected = ref(false)
const connectionEpoch = ref(0) // bumps on every (re)connect — watch to backfill

const subscriptions = new Map<string, StompSubscription>()
const desiredConversations = new Set<string>()
let backoff = 1_000

// Registered by useWebRTC to receive call signaling frames.
let callSignalHandler: ((signal: CallSignal) => void) | null = null

export function useWebSocket() {
  function connect() {
    if (client) return
    const auth = useAuthStore()

    client = new Client({
      webSocketFactory: () => new SockJS(WS_URL),
      // Fresh token each (re)connect attempt — survives access-token rotation.
      beforeConnect: () => {
        client!.connectHeaders = { Authorization: `Bearer ${auth.accessToken ?? ''}` }
      },
      reconnectDelay: backoff,
      heartbeatIncoming: 10_000,
      heartbeatOutgoing: 10_000,
      onConnect: () => {
        connected.value = true
        backoff = 1_000
        client!.reconnectDelay = backoff
        resubscribeAll()
        connectionEpoch.value++
      },
      onWebSocketClose: () => {
        connected.value = false
        subscriptions.clear()
        // Exponential backoff with jitter for the next attempt.
        backoff = Math.min(MAX_BACKOFF, Math.round(backoff * 1.8 + Math.random() * 400))
        if (client) client.reconnectDelay = backoff
      },
      onStompError: (frame) => {
        // A broker ERROR frame (e.g. bad token) — drop tokens and let auth recover.
        console.error('STOMP error', frame.headers['message'])
      },
    })
    client.activate()
  }

  function disconnect() {
    desiredConversations.clear()
    subscriptions.clear()
    client?.deactivate()
    client = null
    connected.value = false
  }

  function resubscribeAll() {
    subscribePresence()
    subscribeUserQueue()
    desiredConversations.forEach(subscribeConversation)
  }

  function subscribePresence() {
    if (!client?.connected) return
    client.subscribe('/topic/presence', onFrame)
  }

  function subscribeUserQueue() {
    if (!client?.connected) return
    client.subscribe('/user/queue/calls', onFrame)
  }

  function subscribeConversation(id: string) {
    desiredConversations.add(id)
    if (!client?.connected || subscriptions.has(id)) return
    subscriptions.set(id, client.subscribe(`/topic/conversations/${id}`, onFrame))
  }

  /** Diff the desired conversation set against active subscriptions. */
  function syncConversations(ids: string[]) {
    ids.forEach(subscribeConversation)
  }

  function sendTyping(conversationId: string, typing: boolean) {
    publish(`/app/conversations/${conversationId}/typing`, { typing })
  }

  function sendRead(conversationId: string, messageId: number) {
    publish(`/app/conversations/${conversationId}/read`, { messageId })
  }

  function sendCallSignal(conversationId: string, signal: CallSignal) {
    publish(`/app/calls/${conversationId}/signal`, signal)
  }

  function onCallSignal(handler: (signal: CallSignal) => void) {
    callSignalHandler = handler
  }

  function publish(destination: string, body: unknown) {
    if (client?.connected) {
      client.publish({ destination, body: JSON.stringify(body) })
    }
  }

  function onFrame(frame: IMessage) {
    let event: WsEvent
    try {
      event = JSON.parse(frame.body) as WsEvent
    } catch {
      return
    }
    dispatch(event)
  }

  return {
    connected,
    connectionEpoch,
    connect,
    disconnect,
    subscribeConversation,
    syncConversations,
    sendTyping,
    sendRead,
    sendCallSignal,
    onCallSignal,
  }
}

function dispatch(event: WsEvent) {
  const chat = useChatStore()
  const users = useUserStore()
  const auth = useAuthStore()
  const convId = event.conversationId

  switch (event.event) {
    case 'MESSAGE_SENT': {
      const msg = event.payload as Message
      chat.applyMessageSent(msg)
      // Ack delivery for messages from others (recipient got it live).
      if (msg.senderId !== auth.user?.id && client?.connected) {
        client.publish({
          destination: `/app/conversations/${msg.conversationId}/delivered`,
          body: JSON.stringify({ messageId: msg.id }),
        })
      }
      break
    }
    case 'MESSAGE_DELIVERED': {
      const p = event.payload as { userId: string; lastDeliveredMessageId: number }
      if (convId) chat.applyDelivered(convId, p.userId, p.lastDeliveredMessageId)
      break
    }
    case 'MESSAGE_EDITED': {
      const p = event.payload as { id: number; content: string | null; editedAt: string | null }
      if (convId) chat.applyEdited(convId, p.id, p.content, p.editedAt)
      break
    }
    case 'MESSAGE_DELETED': {
      const p = event.payload as { id: number; deletedAt: string }
      if (convId) chat.applyDeleted(convId, p.id, p.deletedAt)
      break
    }
    case 'MESSAGE_READ': {
      const p = event.payload as { userId: string; lastReadMessageId: number }
      if (convId) chat.applyRead(convId, p.userId, p.lastReadMessageId)
      break
    }
    case 'TYPING_STARTED':
    case 'TYPING_STOPPED': {
      const p = event.payload as { userId: string }
      if (convId && p.userId !== auth.user?.id) {
        chat.applyTyping(convId, p.userId, event.event === 'TYPING_STARTED')
      }
      break
    }
    case 'USER_ONLINE':
    case 'USER_OFFLINE': {
      const p = event.payload as Presence
      users.setPresence(p)
      break
    }
    case 'CALL_SIGNAL':
      callSignalHandler?.(event.payload as CallSignal)
      break
  }
}
