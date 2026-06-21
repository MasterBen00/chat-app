<script setup lang="ts">
import { computed } from 'vue'
import AppAvatar from '@/components/ui/AppAvatar.vue'
import { useAuthStore } from '@/stores/auth.store'
import { useChatStore } from '@/stores/chat.store'
import { conversationAvatar, conversationTitle, messagePreview } from '@/utils/conversation'
import { formatRelative } from '@/utils/format'
import type { Conversation } from '@/types'

const props = defineProps<{ conversation: Conversation; active: boolean }>()
const auth = useAuthStore()
const chat = useChatStore()

const meId = computed(() => auth.user?.id)
const title = computed(() => conversationTitle(props.conversation, meId.value))
const avatar = computed(() => conversationAvatar(props.conversation, meId.value))
const preview = computed(() => messagePreview(props.conversation.lastMessage))
const typingUsers = computed(() => chat.typing[props.conversation.id] ?? [])
const isTyping = computed(() => typingUsers.value.length > 0)
</script>

<template>
  <button
    class="group flex w-full items-center gap-3 rounded-2xl px-3 py-2.5 text-left transition"
    :class="active ? 'bg-accent/10' : 'hover:bg-surface-2'"
  >
    <AppAvatar
      :src="avatar.src"
      :name="avatar.name"
      :user-id="avatar.userId"
      :size="46"
      :presence="conversation.type === 'DIRECT'"
    />
    <div class="min-w-0 flex-1">
      <div class="flex items-baseline justify-between gap-2">
        <span class="truncate font-semibold text-ink" :class="active ? 'text-accent' : ''">
          {{ title }}
        </span>
        <span v-if="conversation.lastMessage" class="shrink-0 text-[11px] text-faint">
          {{ formatRelative(conversation.lastMessage.createdAt) }}
        </span>
      </div>
      <div class="flex items-center justify-between gap-2">
        <span
          v-if="isTyping"
          class="truncate text-sm font-medium text-accent"
        >
          typing…
        </span>
        <span v-else class="truncate text-sm text-muted">{{ preview }}</span>
        <svg
          v-if="conversation.muted"
          viewBox="0 0 24 24"
          class="size-3.5 shrink-0 text-faint"
          fill="none"
          stroke="currentColor"
          stroke-width="2"
        >
          <path d="M3 3l18 18M9 5a3 3 0 0 1 6 0v4m1.5 5H5l1.5-2V9m9 9a3 3 0 0 1-6 0" stroke-linecap="round" stroke-linejoin="round" />
        </svg>
        <span
          v-if="conversation.unreadCount > 0"
          class="grid h-5 min-w-5 shrink-0 place-items-center rounded-full px-1.5 text-[11px] font-bold"
          :class="conversation.muted ? 'bg-faint/30 text-muted' : 'bg-accent text-accent-contrast'"
        >
          {{ conversation.unreadCount > 99 ? '99+' : conversation.unreadCount }}
        </span>
      </div>
    </div>
  </button>
</template>
