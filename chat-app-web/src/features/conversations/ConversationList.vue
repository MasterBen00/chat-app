<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import ConversationItem from './ConversationItem.vue'
import NewChatDialog from './NewChatDialog.vue'
import ProfileDialog from '@/features/profile/ProfileDialog.vue'
import AppAvatar from '@/components/ui/AppAvatar.vue'
import ThemeToggle from '@/components/ui/ThemeToggle.vue'
import { useAuthStore } from '@/stores/auth.store'
import { useChatStore } from '@/stores/chat.store'
import { messageApi } from '@/api/message.api'
import { conversationTitle } from '@/utils/conversation'
import type { Message } from '@/types'

const auth = useAuthStore()
const chat = useChatStore()

const query = ref('')
const showNewChat = ref(false)
const showProfile = ref(false)
const messageResults = ref<Message[]>([])
const searchingMessages = ref(false)
let searchDebounce: ReturnType<typeof setTimeout> | null = null

const meId = computed(() => auth.user?.id)
const filtered = computed(() => {
  const q = query.value.trim().toLowerCase()
  if (!q) return chat.conversations
  return chat.conversations.filter((c) =>
    conversationTitle(c, meId.value).toLowerCase().includes(q),
  )
})

// Cross-conversation full-text message search (debounced).
watch(query, (q) => {
  if (searchDebounce) clearTimeout(searchDebounce)
  if (q.trim().length < 2) {
    messageResults.value = []
    return
  }
  searchDebounce = setTimeout(async () => {
    searchingMessages.value = true
    try {
      const page = await messageApi.searchAll(q.trim())
      messageResults.value = page.items
    } finally {
      searchingMessages.value = false
    }
  }, 300)
})

function titleFor(conversationId: string) {
  const conv = chat.conversations.find((c) => c.id === conversationId)
  return conv ? conversationTitle(conv, meId.value) : 'Conversation'
}

function openResult(conversationId: string) {
  chat.openConversation(conversationId)
  query.value = ''
  messageResults.value = []
}

const inputClass =
  'w-full rounded-xl border border-border bg-surface-2 py-2.5 pr-3 pl-9 text-sm text-ink outline-none transition placeholder:text-faint focus:border-accent focus:ring-2 focus:ring-accent/20'
</script>

<template>
  <div class="flex h-full flex-col bg-surface">
    <!-- Header -->
    <header class="flex items-center justify-between gap-2 px-4 pt-4 pb-3">
      <div class="flex items-center gap-2">
        <div class="grid size-8 place-items-center rounded-lg bg-accent text-accent-contrast">
          <svg viewBox="0 0 24 24" class="size-5" fill="currentColor">
            <path d="M12 2C7 2 3 5.6 3 10c0 2.4 1.2 4.6 3.2 6L5 21l4.6-2.2c.8.13 1.6.2 2.4.2 5 0 9-3.6 9-8s-4-9-9-9Z" />
          </svg>
        </div>
        <span class="font-display text-lg font-bold tracking-tight text-ink">Ember</span>
      </div>
      <div class="flex items-center gap-1">
        <ThemeToggle />
        <button class="rounded-xl p-0.5 transition hover:opacity-80" @click="showProfile = true">
          <AppAvatar
            :src="auth.user?.profilePicture"
            :name="auth.user?.displayName"
            :user-id="auth.user?.id"
            :size="32"
          />
        </button>
      </div>
    </header>

    <!-- Search + new chat -->
    <div class="flex items-center gap-2 px-4 pb-3">
      <div class="relative flex-1">
        <svg
          viewBox="0 0 24 24"
          class="pointer-events-none absolute top-1/2 left-3 size-4 -translate-y-1/2 text-faint"
          fill="none"
          stroke="currentColor"
          stroke-width="2"
        >
          <circle cx="11" cy="11" r="7" />
          <path d="m20 20-3-3" stroke-linecap="round" />
        </svg>
        <input v-model="query" :class="inputClass" placeholder="Search conversations" />
      </div>
      <button
        class="grid size-10 shrink-0 place-items-center rounded-xl bg-accent text-accent-contrast shadow-lg shadow-accent/25 transition hover:bg-accent-strong active:scale-95"
        aria-label="New conversation"
        @click="showNewChat = true"
      >
        <svg viewBox="0 0 24 24" class="size-5" fill="none" stroke="currentColor" stroke-width="2">
          <path d="M12 5v14M5 12h14" stroke-linecap="round" />
        </svg>
      </button>
    </div>

    <!-- List -->
    <div class="min-h-0 flex-1 space-y-0.5 overflow-y-auto px-2 pb-3">
      <div v-if="chat.loadingConversations" class="space-y-2 px-2 pt-2">
        <div v-for="i in 6" :key="i" class="flex items-center gap-3 py-2">
          <div class="size-11 animate-pulse rounded-full bg-surface-2" />
          <div class="flex-1 space-y-2">
            <div class="h-3 w-1/2 animate-pulse rounded bg-surface-2" />
            <div class="h-2.5 w-3/4 animate-pulse rounded bg-surface-2" />
          </div>
        </div>
      </div>

      <div
        v-else-if="filtered.length === 0"
        class="flex flex-col items-center gap-2 px-6 pt-16 text-center"
      >
        <p class="font-display text-base font-semibold text-ink">No conversations yet</p>
        <p class="text-sm text-muted">Start a new chat to break the ice.</p>
      </div>

      <ConversationItem
        v-for="(conv, i) in filtered"
        :key="conv.id"
        :conversation="conv"
        :active="conv.id === chat.activeId"
        class="animate-fade-up"
        :style="{ animationDelay: `${Math.min(i, 12) * 28}ms` }"
        @click="chat.openConversation(conv.id)"
      />

      <button
        v-if="!query && chat.hasMoreConversations && filtered.length"
        class="mt-1 w-full rounded-xl py-2 text-sm font-medium text-muted transition hover:bg-surface-2 hover:text-ink disabled:opacity-50"
        :disabled="chat.loadingConversations"
        @click="chat.loadMoreConversations()"
      >
        {{ chat.loadingConversations ? 'Loading…' : 'Load more' }}
      </button>

      <!-- Cross-conversation message search results -->
      <div v-if="query.trim().length >= 2" class="mt-2 px-1">
        <p class="px-2 pb-1 text-xs font-semibold tracking-wide text-faint uppercase">Messages</p>
        <p v-if="searchingMessages" class="px-2 py-2 text-sm text-faint">Searching…</p>
        <p
          v-else-if="messageResults.length === 0"
          class="px-2 py-2 text-sm text-faint"
        >
          No matching messages.
        </p>
        <button
          v-for="m in messageResults"
          :key="m.id"
          class="w-full rounded-xl px-3 py-2 text-left transition hover:bg-surface-2"
          @click="openResult(m.conversationId)"
        >
          <p class="truncate text-sm text-ink">{{ m.content }}</p>
          <p class="truncate text-xs text-muted">in {{ titleFor(m.conversationId) }}</p>
        </button>
      </div>
    </div>

    <NewChatDialog v-if="showNewChat" @close="showNewChat = false" />
    <ProfileDialog v-if="showProfile" @close="showProfile = false" />
  </div>
</template>
