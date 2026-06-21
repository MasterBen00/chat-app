<script setup lang="ts">
import { nextTick, ref } from 'vue'
import { messageApi } from '@/api/message.api'
import { errorMessage } from '@/api/http'
import { useChatStore } from '@/stores/chat.store'
import { useNotificationStore } from '@/stores/notification.store'
import { useTyping } from '@/composables/useTyping'
import { formatBytes } from '@/utils/format'

const props = defineProps<{ conversationId: string }>()
const chat = useChatStore()
const notify = useNotificationStore()
const { onInput: notifyTyping, stop: stopTyping } = useTyping(() => props.conversationId)

const text = ref('')
const pending = ref<File[]>([])
const sending = ref(false)
const textarea = ref<HTMLTextAreaElement>()
const fileInput = ref<HTMLInputElement>()

function autoGrow() {
  const el = textarea.value
  if (!el) return
  el.style.height = 'auto'
  el.style.height = `${Math.min(el.scrollHeight, 160)}px`
}

function onInput() {
  autoGrow()
  notifyTyping()
}

function pickFiles(e: Event) {
  const files = Array.from((e.target as HTMLInputElement).files ?? [])
  pending.value.push(...files)
  if (fileInput.value) fileInput.value.value = ''
}

async function send() {
  const body = text.value.trim()
  if (!body && pending.value.length === 0) return
  sending.value = true
  stopTyping()
  try {
    const replyToId = chat.replyTarget?.id ?? null
    if (pending.value.length) {
      const uploaded = await Promise.all(pending.value.map((f) => messageApi.upload(f)))
      const allImages = pending.value.every((f) => f.type.startsWith('image/'))
      await chat.sendMessage({
        type: allImages ? 'IMAGE' : 'FILE',
        content: body || undefined,
        attachmentIds: uploaded.map((a) => a.id),
        replyToId,
      })
    } else {
      await chat.sendMessage({ type: 'TEXT', content: body, replyToId })
    }
    text.value = ''
    pending.value = []
    await nextTick()
    autoGrow()
  } catch (err) {
    notify.error(errorMessage(err))
  } finally {
    sending.value = false
  }
}
</script>

<template>
  <div class="border-t border-border bg-surface px-3 py-3 sm:px-4">
    <!-- Reply preview -->
    <div
      v-if="chat.replyTarget"
      class="mb-2 flex items-center gap-2 rounded-lg border-l-2 border-accent bg-surface-2 px-3 py-1.5"
    >
      <div class="min-w-0 flex-1">
        <p class="text-xs font-semibold text-accent">Replying to a message</p>
        <p class="truncate text-sm text-muted">{{ chat.replyTarget.content ?? 'Attachment' }}</p>
      </div>
      <button
        class="grid size-6 place-items-center rounded-full text-muted hover:bg-border"
        aria-label="Cancel reply"
        @click="chat.clearReplyTarget()"
      >
        ×
      </button>
    </div>

    <!-- Attachment previews -->
    <div v-if="pending.length" class="mb-2 flex flex-wrap gap-2">
      <div
        v-for="(f, i) in pending"
        :key="i"
        class="flex items-center gap-2 rounded-lg border border-border bg-surface-2 py-1 pr-1 pl-2.5 text-xs"
      >
        <span class="max-w-40 truncate font-medium text-ink">{{ f.name }}</span>
        <span class="text-faint">{{ formatBytes(f.size) }}</span>
        <button
          class="grid size-5 place-items-center rounded-full text-muted hover:bg-border"
          @click="pending.splice(i, 1)"
        >
          ×
        </button>
      </div>
    </div>

    <div class="flex items-end gap-2">
      <button
        class="grid size-10 shrink-0 place-items-center rounded-xl text-muted transition hover:bg-surface-2 hover:text-ink"
        aria-label="Attach file"
        @click="fileInput?.click()"
      >
        <svg viewBox="0 0 24 24" class="size-5" fill="none" stroke="currentColor" stroke-width="2">
          <path d="M21 11.5 12.5 20a5 5 0 0 1-7-7l8-8a3.5 3.5 0 0 1 5 5l-8 8a2 2 0 0 1-3-3l7.5-7.5" stroke-linecap="round" stroke-linejoin="round" />
        </svg>
      </button>
      <input
        ref="fileInput"
        type="file"
        multiple
        accept="image/*,.pdf,.doc,.docx,.xls,.xlsx,.ppt,.pptx,.txt,.csv,.zip"
        class="hidden"
        @change="pickFiles"
      />

      <textarea
        ref="textarea"
        v-model="text"
        rows="1"
        placeholder="Write a message…"
        class="max-h-40 flex-1 resize-none rounded-2xl border border-border bg-surface-2 px-4 py-2.5 text-[15px] text-ink outline-none transition placeholder:text-faint focus:border-accent focus:ring-2 focus:ring-accent/20"
        @input="onInput"
        @keydown.enter.exact.prevent="send"
        @blur="stopTyping"
      />

      <button
        class="grid size-10 shrink-0 place-items-center rounded-xl bg-accent text-accent-contrast shadow-lg shadow-accent/25 transition hover:bg-accent-strong active:scale-95 disabled:opacity-40"
        :disabled="sending || (!text.trim() && pending.length === 0)"
        aria-label="Send"
        @click="send"
      >
        <svg viewBox="0 0 24 24" class="size-5" fill="none" stroke="currentColor" stroke-width="2">
          <path d="M4 12 20 4l-6 16-3-7-7-1Z" stroke-linejoin="round" />
        </svg>
      </button>
    </div>
  </div>
</template>
