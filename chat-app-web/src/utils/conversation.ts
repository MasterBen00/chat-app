import type { Conversation, Member, Message } from '@/types'

/** The "other" participant in a direct conversation (relative to the current user). */
export function otherMember(conv: Conversation, meId: string | undefined): Member | undefined {
  if (conv.type !== 'DIRECT') return undefined
  return conv.members.find((m) => m.userId !== meId) ?? conv.members[0]
}

export function conversationTitle(conv: Conversation, meId: string | undefined): string {
  if (conv.type === 'GROUP') return conv.name ?? 'Group'
  const other = otherMember(conv, meId)
  return other?.displayName ?? other?.username ?? 'Conversation'
}

export function conversationAvatar(conv: Conversation, meId: string | undefined) {
  if (conv.type === 'GROUP') {
    return { src: conv.avatar, name: conv.name ?? 'Group', userId: conv.id }
  }
  const other = otherMember(conv, meId)
  return {
    src: other?.profilePicture ?? null,
    name: other?.displayName ?? other?.username ?? '?',
    userId: other?.userId ?? null,
  }
}

export function messagePreview(msg: Message | null): string {
  if (!msg) return 'No messages yet'
  if (msg.deletedAt) return 'Message deleted'
  switch (msg.type) {
    case 'IMAGE':
      return '📷 Photo'
    case 'FILE':
      return '📎 Attachment'
    case 'CALL':
      return '📞 ' + (msg.content ?? 'Call')
    case 'SYSTEM':
      return msg.content ?? ''
    default:
      return msg.content ?? ''
  }
}
