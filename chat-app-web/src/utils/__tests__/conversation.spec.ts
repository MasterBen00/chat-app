import { describe, it, expect } from 'vitest'
import { conversationTitle, otherMember, messagePreview } from '@/utils/conversation'
import type { Conversation, Member, Message } from '@/types'

function member(id: string, name: string): Member {
  return { userId: id, username: name.toLowerCase(), displayName: name, profilePicture: null, role: 'MEMBER' }
}

function conv(partial: Partial<Conversation>): Conversation {
  return {
    id: 'c1',
    type: 'DIRECT',
    name: null,
    description: null,
    avatar: null,
    createdBy: 'me',
    members: [],
    lastMessage: null,
    unreadCount: 0,
    muted: false,
    createdAt: '2026-01-01T00:00:00Z',
    ...partial,
  }
}

describe('conversation utils', () => {
  it('picks the other participant in a direct conversation', () => {
    const c = conv({ type: 'DIRECT', members: [member('me', 'Me'), member('u2', 'Bob')] })
    expect(otherMember(c, 'me')?.userId).toBe('u2')
    expect(conversationTitle(c, 'me')).toBe('Bob')
  })

  it('uses the group name for group conversations', () => {
    const c = conv({ type: 'GROUP', name: 'Project X', members: [member('me', 'Me')] })
    expect(otherMember(c, 'me')).toBeUndefined()
    expect(conversationTitle(c, 'me')).toBe('Project X')
  })

  it('renders message previews by type', () => {
    const base: Message = {
      id: 1, conversationId: 'c1', senderId: 'u2', type: 'TEXT', content: 'hello',
      replyToId: null, replyTo: null, attachments: [], createdAt: '', editedAt: null, deletedAt: null,
    }
    expect(messagePreview(base)).toBe('hello')
    expect(messagePreview({ ...base, type: 'IMAGE', content: null })).toBe('📷 Photo')
    expect(messagePreview({ ...base, deletedAt: '2026-01-01T00:00:00Z' })).toBe('Message deleted')
    expect(messagePreview(null)).toBe('No messages yet')
  })
})
