<script setup lang="ts">
import { computed, nextTick, ref } from 'vue'
import AppAvatar from '@/components/ui/AppAvatar.vue'
import { useAuthStore } from '@/stores/auth.store'
import { useChatStore, type ChatMessage } from '@/stores/chat.store'
import { formatTime, formatBytes } from '@/utils/format'
import type { Conversation } from '@/types'

const props = defineProps<{
  message: ChatMessage
  conversation: Conversation
  showSender: boolean
}>()

const auth = useAuthStore()
const chat = useChatStore()

const isOwn = computed(() => props.message.senderId === auth.user?.id)
const sender = computed(() =>
  props.conversation.members.find((m) => m.userId === props.message.senderId),
)
const isGroup = computed(() => props.conversation.type === 'GROUP')
const images = computed(() => props.message.attachments.filter((a) => a.contentType.startsWith('image/')))
const files = computed(() => props.message.attachments.filter((a) => !a.contentType.startsWith('image/')))

const seen = computed(
  () => isOwn.value && chat.seenWatermark(props.conversation.id) >= props.message.id,
)
const delivered = computed(
  () => isOwn.value && chat.deliveredWatermark(props.conversation.id) >= props.message.id,
)

const editing = ref(false)
const draft = ref('')
const editBox = ref<HTMLTextAreaElement>()

async function startEdit() {
  editing.value = true
  draft.value = props.message.content ?? ''
  await nextTick()
  editBox.value?.focus()
}
async function saveEdit() {
  const next = draft.value.trim()
  editing.value = false
  if (next && next !== props.message.content) {
    await chat.editMessage(props.message.id, next)
  }
}
function remove() {
  if (confirm('Delete this message?')) {
    chat.deleteMessage(props.message.id, props.conversation.id)
  }
}
</script>

<template>
  <div class="group flex gap-2.5" :class="isOwn ? 'flex-row-reverse' : ''" data-testid="message">
    <div class="w-8 shrink-0">
      <AppAvatar
        v-if="!isOwn && isGroup && showSender"
        :src="sender?.profilePicture"
        :name="sender?.displayName"
        :user-id="message.senderId"
        :size="32"
      />
    </div>

    <div class="flex max-w-[78%] flex-col" :class="isOwn ? 'items-end' : 'items-start'">
      <span v-if="!isOwn && isGroup && showSender" class="mb-0.5 px-1 text-xs font-semibold text-accent">
        {{ sender?.displayName ?? sender?.username }}
      </span>

      <div
        class="relative rounded-[var(--radius-bubble)] px-3.5 py-2.5 text-[15px] leading-relaxed shadow-sm"
        :class="
          isOwn
            ? 'rounded-br-md bg-bubble-own text-accent-contrast'
            : 'rounded-bl-md border border-border bg-bubble-other text-ink'
        "
      >
        <!-- Deleted -->
        <p v-if="message.deletedAt" class="text-sm italic opacity-70">This message was deleted</p>

        <template v-else>
          <!-- Reply preview -->
          <div
            v-if="message.replyTo"
            class="mb-1.5 rounded-lg border-l-2 px-2 py-1 text-xs"
            :class="isOwn ? 'border-white/60 bg-black/10' : 'border-accent bg-accent/5'"
          >
            <span class="line-clamp-2 opacity-80">
              {{ message.replyTo.deleted ? 'Deleted message' : message.replyTo.content }}
            </span>
          </div>

          <!-- Images -->
          <div v-if="images.length" class="mb-1.5 grid gap-1.5" :class="images.length > 1 ? 'grid-cols-2' : ''">
            <a v-for="a in images" :key="a.id" :href="a.url" target="_blank" rel="noopener">
              <img
                :src="a.thumbnailUrl ?? a.url"
                :alt="a.fileName"
                loading="lazy"
                class="max-h-64 w-full rounded-xl object-cover"
              />
            </a>
          </div>

          <!-- Files -->
          <a
            v-for="a in files"
            :key="a.id"
            :href="a.url"
            target="_blank"
            rel="noopener"
            class="mb-1.5 flex items-center gap-2.5 rounded-xl p-2 transition"
            :class="isOwn ? 'bg-black/10 hover:bg-black/15' : 'bg-surface-2 hover:bg-border/50'"
          >
            <span class="grid size-9 shrink-0 place-items-center rounded-lg bg-accent/15 text-accent">
              <svg viewBox="0 0 24 24" class="size-5" fill="none" stroke="currentColor" stroke-width="2">
                <path d="M13 2v6h6M7 2h7l5 5v13a1 1 0 0 1-1 1H7a1 1 0 0 1-1-1V3a1 1 0 0 1 1-1Z" stroke-linejoin="round" />
              </svg>
            </span>
            <span class="min-w-0">
              <span class="block truncate text-sm font-medium">{{ a.fileName }}</span>
              <span class="text-xs opacity-70">{{ formatBytes(a.sizeBytes) }}</span>
            </span>
          </a>

          <!-- Editing -->
          <div v-if="editing" class="w-64">
            <textarea
              ref="editBox"
              v-model="draft"
              rows="2"
              class="w-full resize-none rounded-lg bg-black/10 p-2 text-sm outline-none"
              @keydown.enter.exact.prevent="saveEdit"
              @keydown.esc="editing = false"
            />
            <div class="mt-1 flex justify-end gap-2 text-xs">
              <button class="opacity-70 hover:opacity-100" @click="editing = false">cancel</button>
              <button class="font-semibold" @click="saveEdit">save</button>
            </div>
          </div>
          <!-- Text -->
          <p v-else-if="message.content" class="break-words whitespace-pre-wrap">{{ message.content }}</p>
        </template>

        <!-- Meta -->
        <div
          class="mt-1 flex items-center justify-end gap-1 text-[10px]"
          :class="isOwn ? 'text-white/70' : 'text-faint'"
          :data-receipt="
            isOwn && !message.deletedAt
              ? message._status === 'sending'
                ? 'sending'
                : seen
                  ? 'seen'
                  : delivered
                    ? 'delivered'
                    : 'sent'
              : undefined
          "
        >
          <span v-if="message.editedAt && !message.deletedAt">edited</span>
          <span>{{ formatTime(message.createdAt) }}</span>
          <template v-if="isOwn && !message.deletedAt">
            <svg v-if="message._status === 'sending'" viewBox="0 0 24 24" class="size-3" fill="none" stroke="currentColor" stroke-width="2">
              <circle cx="12" cy="12" r="9" /><path d="M12 7v5l3 2" stroke-linecap="round" />
            </svg>
            <span v-else-if="message._status === 'failed'" class="text-white">!</span>
            <svg v-else viewBox="0 0 24 24" class="size-3.5" :class="seen ? 'text-white' : 'text-white/60'" fill="none" stroke="currentColor" stroke-width="2.5">
              <path d="m2 13 4 4L14 7" stroke-linecap="round" stroke-linejoin="round" />
              <path v-if="delivered || seen" d="m9 13 4 4L22 7" stroke-linecap="round" stroke-linejoin="round" />
            </svg>
          </template>
        </div>
      </div>
    </div>

    <!-- Hover actions -->
    <div
      v-if="!message.deletedAt && !editing"
      class="flex items-center gap-0.5 self-center opacity-0 transition group-hover:opacity-100"
    >
      <button
        class="grid size-7 place-items-center rounded-lg text-muted hover:bg-surface-2 hover:text-ink"
        aria-label="Reply"
        @click="chat.setReplyTarget(message)"
      >
        <svg viewBox="0 0 24 24" class="size-3.5" fill="none" stroke="currentColor" stroke-width="2">
          <path d="M9 17H7a4 4 0 0 1 0-8h10m0 0-3-3m3 3-3 3" stroke-linecap="round" stroke-linejoin="round" />
        </svg>
      </button>
      <button
        v-if="isOwn && message.type === 'TEXT'"
        class="grid size-7 place-items-center rounded-lg text-muted hover:bg-surface-2 hover:text-ink"
        @click="startEdit"
        aria-label="Edit"
      >
        <svg viewBox="0 0 24 24" class="size-3.5" fill="none" stroke="currentColor" stroke-width="2">
          <path d="M4 20h4L19 9l-4-4L4 16zM14 6l4 4" stroke-linecap="round" stroke-linejoin="round" />
        </svg>
      </button>
      <button
        v-if="isOwn"
        class="grid size-7 place-items-center rounded-lg text-muted hover:bg-danger/10 hover:text-danger"
        @click="remove"
        aria-label="Delete"
      >
        <svg viewBox="0 0 24 24" class="size-3.5" fill="none" stroke="currentColor" stroke-width="2">
          <path d="M4 7h16M9 7V4h6v3m-8 0 1 13h8l1-13" stroke-linecap="round" stroke-linejoin="round" />
        </svg>
      </button>
    </div>
  </div>
</template>
