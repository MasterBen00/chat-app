<script setup lang="ts">
import { computed } from 'vue'
import AppAvatar from '@/components/ui/AppAvatar.vue'
import MessageList from './MessageList.vue'
import MessageComposer from './MessageComposer.vue'
import TypingIndicator from './TypingIndicator.vue'
import { useAuthStore } from '@/stores/auth.store'
import { useChatStore } from '@/stores/chat.store'
import { useUserStore } from '@/stores/user.store'
import { useWebRTC } from '@/composables/useWebRTC'
import type { CallMedia } from '@/types'
import { conversationAvatar, conversationTitle, otherMember } from '@/utils/conversation'
import { formatLastSeen } from '@/utils/format'

defineEmits<{ toggleDetails: []; back: [] }>()

const auth = useAuthStore()
const chat = useChatStore()
const userStore = useUserStore()
const rtc = useWebRTC()

function startCall(media: CallMedia) {
  if (!conv.value || conv.value.type !== 'DIRECT') return
  const peer = otherMember(conv.value, meId.value)
  if (peer) rtc.startCall(conv.value.id, peer.userId, title.value, media)
}

const conv = computed(() => chat.activeConversation)
const meId = computed(() => auth.user?.id)
const title = computed(() => (conv.value ? conversationTitle(conv.value, meId.value) : ''))
const avatar = computed(() =>
  conv.value ? conversationAvatar(conv.value, meId.value) : { src: null, name: '', userId: null },
)

const typingNames = computed(() => {
  if (!conv.value) return []
  const ids = chat.typing[conv.value.id] ?? []
  return ids
    .map((id) => conv.value!.members.find((m) => m.userId === id))
    .map((m) => m?.displayName ?? m?.username ?? 'Someone')
})

const subtitle = computed(() => {
  if (!conv.value) return ''
  if (conv.value.type === 'GROUP') {
    return `${conv.value.members.length} members`
  }
  const other = otherMember(conv.value, meId.value)
  if (!other) return ''
  return userStore.isOnline(other.userId) ? 'online' : formatLastSeen(userStore.lastSeen(other.userId))
})
</script>

<template>
  <!-- Empty state -->
  <div
    v-if="!conv"
    class="flex h-full flex-col items-center justify-center gap-4 bg-bg px-6 text-center"
  >
    <div class="grid size-20 place-items-center rounded-3xl bg-accent/10 text-accent">
      <svg viewBox="0 0 24 24" class="size-10" fill="none" stroke="currentColor" stroke-width="1.5">
        <path d="M21 11.5a8.4 8.4 0 0 1-9 8.4 9 9 0 0 1-2.4-.3L5 21l1.3-4A8.4 8.4 0 1 1 21 11.5Z" stroke-linejoin="round" />
      </svg>
    </div>
    <div>
      <h2 class="font-display text-xl font-bold text-ink">Your messages</h2>
      <p class="mt-1 max-w-xs text-sm text-muted">
        Pick a conversation on the left, or start a new one to begin chatting.
      </p>
    </div>
  </div>

  <!-- Active conversation -->
  <div v-else class="flex h-full flex-col bg-bg">
    <header class="flex items-center gap-3 border-b border-border bg-surface px-3 py-2.5 sm:px-4">
      <button
        class="grid size-9 place-items-center rounded-xl text-muted hover:bg-surface-2 lg:hidden"
        aria-label="Back"
        @click="$emit('back')"
      >
        <svg viewBox="0 0 24 24" class="size-5" fill="none" stroke="currentColor" stroke-width="2">
          <path d="M15 18 9 12l6-6" stroke-linecap="round" stroke-linejoin="round" />
        </svg>
      </button>

      <button class="flex min-w-0 flex-1 items-center gap-3 text-left" @click="$emit('toggleDetails')">
        <AppAvatar
          :src="avatar.src"
          :name="avatar.name"
          :user-id="avatar.userId"
          :size="40"
          :presence="conv.type === 'DIRECT'"
        />
        <div class="min-w-0">
          <p class="truncate font-semibold text-ink">{{ title }}</p>
          <TypingIndicator v-if="typingNames.length" :names="typingNames" />
          <p v-else class="truncate text-xs text-muted">{{ subtitle }}</p>
        </div>
      </button>

      <template v-if="conv.type === 'DIRECT'">
        <button
          class="grid size-9 place-items-center rounded-xl text-muted transition hover:bg-surface-2 hover:text-ink"
          aria-label="Audio call"
          @click="startCall('audio')"
        >
          <svg viewBox="0 0 24 24" class="size-5" fill="currentColor"><path d="M6.6 10.8a15 15 0 0 0 6.6 6.6l2.2-2.2a1 1 0 0 1 1-.24 11 11 0 0 0 3.5.56 1 1 0 0 1 1 1V20a1 1 0 0 1-1 1A17 17 0 0 1 3 4a1 1 0 0 1 1-1h3.5a1 1 0 0 1 1 1c0 1.2.2 2.4.56 3.5a1 1 0 0 1-.24 1Z"/></svg>
        </button>
        <button
          class="grid size-9 place-items-center rounded-xl text-muted transition hover:bg-surface-2 hover:text-ink"
          aria-label="Video call"
          @click="startCall('video')"
        >
          <svg viewBox="0 0 24 24" class="size-5" fill="currentColor"><path d="M17 10.5V7a1 1 0 0 0-1-1H4a1 1 0 0 0-1 1v10a1 1 0 0 0 1 1h12a1 1 0 0 0 1-1v-3.5l4 4v-11l-4 4Z"/></svg>
        </button>
      </template>

      <button
        class="grid size-9 place-items-center rounded-xl text-muted transition hover:bg-surface-2 hover:text-ink"
        aria-label="Conversation details"
        @click="$emit('toggleDetails')"
      >
        <svg viewBox="0 0 24 24" class="size-5" fill="none" stroke="currentColor" stroke-width="2">
          <circle cx="12" cy="12" r="9" /><path d="M12 11v5m0-8h.01" stroke-linecap="round" />
        </svg>
      </button>
    </header>

    <MessageList :conversation="conv" />
    <MessageComposer :conversation-id="conv.id" />
  </div>
</template>
