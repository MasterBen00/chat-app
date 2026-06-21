// Shared types mirroring the backend DTOs (Phase 1/2) and WS contract (Phase 3).

export interface User {
  id: string
  username: string
  displayName: string
  profilePicture: string | null
}

export interface Me extends User {
  email: string
  emailVerified: boolean
  createdAt: string
}

export interface AuthResponse {
  accessToken: string
  refreshToken: string
  tokenType: string
  expiresIn: number
  user: User
}

export type ConversationType = 'DIRECT' | 'GROUP'
export type MemberRole = 'OWNER' | 'ADMIN' | 'MEMBER'
export type MessageType = 'TEXT' | 'IMAGE' | 'FILE' | 'SYSTEM' | 'CALL'

export interface Member {
  userId: string
  username: string | null
  displayName: string | null
  profilePicture: string | null
  role: MemberRole
}

export interface Attachment {
  id: string
  fileName: string
  contentType: string
  sizeBytes: number
  width: number | null
  height: number | null
  url: string
  thumbnailUrl: string | null
}

export interface ReplyPreview {
  id: number
  senderId: string
  content: string | null
  deleted: boolean
}

export interface Message {
  id: number
  conversationId: string
  senderId: string
  type: MessageType
  content: string | null
  replyToId: number | null
  replyTo: ReplyPreview | null
  attachments: Attachment[]
  createdAt: string
  editedAt: string | null
  deletedAt: string | null
}

export interface Conversation {
  id: string
  type: ConversationType
  name: string | null
  description: string | null
  avatar: string | null
  createdBy: string
  members: Member[]
  lastMessage: Message | null
  unreadCount: number
  muted: boolean
  createdAt: string
}

export interface MessagePage {
  items: Message[]
  nextCursor: number | null
  hasMore: boolean
}

export interface Presence {
  userId: string
  online: boolean
  lastSeen: string | null
}

/** Spring Data Page envelope (used by user search). */
export interface Page<T> {
  content: T[]
  totalElements: number
  totalPages: number
  number: number
  size: number
  first: boolean
  last: boolean
}

// --- WebSocket events ---

export type WsEventType =
  | 'MESSAGE_SENT'
  | 'MESSAGE_EDITED'
  | 'MESSAGE_DELETED'
  | 'MESSAGE_DELIVERED'
  | 'MESSAGE_READ'
  | 'TYPING_STARTED'
  | 'TYPING_STOPPED'
  | 'USER_ONLINE'
  | 'USER_OFFLINE'
  | 'CALL_SIGNAL'

export interface WsEvent<P = unknown> {
  event: WsEventType
  conversationId: string | null
  timestamp: string
  payload: P
}

// --- WebRTC calling ---

export type CallSignalType = 'OFFER' | 'ANSWER' | 'ICE' | 'REJECT' | 'CANCEL' | 'END' | 'BUSY'
export type CallMedia = 'audio' | 'video'

export interface CallSignal {
  callId: string
  type: CallSignalType
  to?: string | null
  media?: CallMedia | null
  sdp?: string | null
  candidate?: string | null
  from?: string | null
  conversationId?: string | null
}

export interface IceServer {
  urls: string[]
  username?: string | null
  credential?: string | null
}

export interface ApiError {
  timestamp: string
  status: number
  error: string
  code: string
  message: string
  path: string
  fieldErrors: { field: string; message: string }[]
}
