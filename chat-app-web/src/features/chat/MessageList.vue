<script setup lang="ts">
import { computed, nextTick, ref, watch } from 'vue'
import MessageBubble from './MessageBubble.vue'
import { useChatStore } from '@/stores/chat.store'
import { formatDayLabel } from '@/utils/format'
import type { Conversation } from '@/types'

const props = defineProps<{ conversation: Conversation }>()
const chat = useChatStore()

const scrollEl = ref<HTMLElement>()
const messages = computed(() => chat.activeMessages)

interface Row {
  key: string
  daySeparator: string | null
  showSender: boolean
  message: (typeof messages.value)[number]
}

const rows = computed<Row[]>(() => {
  const out: Row[] = []
  let prevDay = ''
  let prevSender = ''
  let prevTime = 0
  for (const m of messages.value) {
    const day = formatDayLabel(m.createdAt)
    const t = new Date(m.createdAt).getTime()
    const gap = t - prevTime > 5 * 60 * 1000
    out.push({
      key: `${m.id}-${m._clientId ?? ''}`,
      daySeparator: day !== prevDay ? day : null,
      showSender: m.senderId !== prevSender || gap || day !== prevDay,
      message: m,
    })
    prevDay = day
    prevSender = m.senderId
    prevTime = t
  }
  return out
})

function nearBottom(): boolean {
  const el = scrollEl.value
  if (!el) return true
  return el.scrollHeight - el.scrollTop - el.clientHeight < 140
}

function scrollToBottom(behavior: ScrollBehavior = 'auto') {
  nextTick(() => {
    const el = scrollEl.value
    if (el) el.scrollTo({ top: el.scrollHeight, behavior })
  })
}

let loadingOlder = false
async function onScroll() {
  const el = scrollEl.value
  if (!el || loadingOlder) return
  if (el.scrollTop < 80 && chat.meta[props.conversation.id]?.hasMore) {
    loadingOlder = true
    const prevHeight = el.scrollHeight
    const added = await chat.loadOlder(props.conversation.id)
    if (added) {
      await nextTick()
      el.scrollTop = el.scrollHeight - prevHeight // anchor viewport
    }
    loadingOlder = false
  }
}

// New messages: stick to bottom unless the user has scrolled up to read history.
watch(
  () => messages.value.length,
  (len, prev) => {
    if (len > prev && nearBottom()) scrollToBottom('smooth')
  },
)
// Switching conversation jumps to the latest message.
watch(
  () => props.conversation.id,
  () => scrollToBottom('auto'),
  { immediate: true },
)
</script>

<template>
  <div ref="scrollEl" class="min-h-0 flex-1 space-y-3 overflow-y-auto px-4 py-5 sm:px-6" @scroll="onScroll">
    <p
      v-if="chat.meta[conversation.id]?.loading && messages.length"
      class="text-center text-xs text-faint"
    >
      Loading earlier messages…
    </p>

    <template v-for="row in rows" :key="row.key">
      <div v-if="row.daySeparator" class="flex justify-center py-1">
        <span class="rounded-full bg-surface-2 px-3 py-1 text-[11px] font-semibold text-muted">
          {{ row.daySeparator }}
        </span>
      </div>
      <div v-if="row.message.type === 'SYSTEM'" class="flex justify-center py-0.5">
        <span class="rounded-full bg-surface-2 px-3 py-1 text-xs text-muted">
          {{ row.message.content }}
        </span>
      </div>
      <div v-else-if="row.message.type === 'CALL'" class="flex justify-center py-0.5">
        <span
          class="inline-flex items-center gap-1.5 rounded-full px-3 py-1 text-xs"
          :class="
            row.message.content?.startsWith('Missed')
              ? 'bg-danger/10 text-danger'
              : 'bg-surface-2 text-muted'
          "
        >
          <svg viewBox="0 0 24 24" class="size-3.5" fill="currentColor">
            <path d="M6.6 10.8a15 15 0 0 0 6.6 6.6l2.2-2.2a1 1 0 0 1 1-.24 11 11 0 0 0 3.5.56 1 1 0 0 1 1 1V20a1 1 0 0 1-1 1A17 17 0 0 1 3 4a1 1 0 0 1 1-1h3.5a1 1 0 0 1 1 1c0 1.2.2 2.4.56 3.5a1 1 0 0 1-.24 1Z" />
          </svg>
          {{ row.message.content }}
        </span>
      </div>
      <MessageBubble
        v-else
        :message="row.message"
        :conversation="conversation"
        :show-sender="row.showSender"
      />
    </template>
  </div>
</template>
