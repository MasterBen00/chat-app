<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import AppModal from '@/components/ui/AppModal.vue'
import AppButton from '@/components/ui/AppButton.vue'
import AppAvatar from '@/components/ui/AppAvatar.vue'
import { conversationApi } from '@/api/conversation.api'
import { errorMessage } from '@/api/http'
import { useAuthStore } from '@/stores/auth.store'
import { useUserStore } from '@/stores/user.store'
import { useChatStore } from '@/stores/chat.store'
import { useNotificationStore } from '@/stores/notification.store'
import type { User } from '@/types'

const emit = defineEmits<{ close: [] }>()

const auth = useAuthStore()
const userStore = useUserStore()
const chat = useChatStore()
const notify = useNotificationStore()

const mode = ref<'direct' | 'group'>('direct')
const query = ref('')
const groupName = ref('')
const selected = ref<User[]>([])
const creating = ref(false)
let debounce: ReturnType<typeof setTimeout> | null = null

const results = computed(() =>
  userStore.searchResults.filter((u) => u.id !== auth.user?.id),
)

watch(query, (q) => {
  if (debounce) clearTimeout(debounce)
  debounce = setTimeout(() => userStore.search(q), 250)
})

function toggle(user: User) {
  const i = selected.value.findIndex((u) => u.id === user.id)
  if (i >= 0) selected.value.splice(i, 1)
  else selected.value.push(user)
}
const isSelected = (id: string) => selected.value.some((u) => u.id === id)

async function startDirect(user: User) {
  creating.value = true
  try {
    const conv = await conversationApi.createDirect(user.id)
    chat.upsertConversation(conv)
    await chat.openConversation(conv.id)
    emit('close')
  } catch (err) {
    notify.error(errorMessage(err))
  } finally {
    creating.value = false
  }
}

async function createGroup() {
  if (!groupName.value.trim() || selected.value.length === 0) return
  creating.value = true
  try {
    const conv = await conversationApi.createGroup(
      groupName.value.trim(),
      selected.value.map((u) => u.id),
    )
    chat.upsertConversation(conv)
    await chat.openConversation(conv.id)
    emit('close')
  } catch (err) {
    notify.error(errorMessage(err))
  } finally {
    creating.value = false
  }
}

const inputClass =
  'w-full rounded-xl border border-border bg-surface-2 px-4 py-2.5 text-sm text-ink outline-none transition placeholder:text-faint focus:border-accent focus:ring-2 focus:ring-accent/20'
</script>

<template>
  <AppModal title="New conversation" @close="emit('close')">
    <div class="mb-4 flex gap-1 rounded-xl bg-surface-2 p-1">
      <button
        v-for="m in (['direct', 'group'] as const)"
        :key="m"
        class="flex-1 rounded-lg py-1.5 text-sm font-semibold capitalize transition"
        :class="mode === m ? 'bg-surface text-ink shadow-sm' : 'text-muted hover:text-ink'"
        @click="mode = m"
      >
        {{ m === 'direct' ? 'Direct message' : 'Group' }}
      </button>
    </div>

    <input
      v-if="mode === 'group'"
      v-model="groupName"
      :class="[inputClass, 'mb-3']"
      placeholder="Group name"
    />

    <div v-if="mode === 'group' && selected.length" class="mb-3 flex flex-wrap gap-1.5">
      <span
        v-for="u in selected"
        :key="u.id"
        class="flex items-center gap-1 rounded-full bg-accent/10 py-1 pr-1 pl-2.5 text-xs font-medium text-accent"
      >
        {{ u.displayName }}
        <button class="grid size-4 place-items-center rounded-full hover:bg-accent/20" @click="toggle(u)">
          ×
        </button>
      </span>
    </div>

    <input v-model="query" :class="inputClass" placeholder="Search people…" autofocus />

    <div class="mt-3 max-h-72 space-y-1 overflow-y-auto">
      <p v-if="userStore.searching" class="py-6 text-center text-sm text-faint">Searching…</p>
      <p
        v-else-if="query.length >= 2 && results.length === 0"
        class="py-6 text-center text-sm text-faint"
      >
        No people found.
      </p>
      <button
        v-for="u in results"
        :key="u.id"
        class="flex w-full items-center gap-3 rounded-xl p-2 text-left transition hover:bg-surface-2"
        @click="mode === 'direct' ? startDirect(u) : toggle(u)"
      >
        <AppAvatar :src="u.profilePicture" :name="u.displayName" :user-id="u.id" :size="40" presence />
        <div class="min-w-0 flex-1">
          <p class="truncate font-medium text-ink">{{ u.displayName }}</p>
          <p class="truncate text-xs text-muted">@{{ u.username }}</p>
        </div>
        <span
          v-if="mode === 'group'"
          class="grid size-5 place-items-center rounded-md border"
          :class="isSelected(u.id) ? 'border-accent bg-accent text-accent-contrast' : 'border-border'"
        >
          <svg v-if="isSelected(u.id)" viewBox="0 0 24 24" class="size-3.5" fill="none" stroke="currentColor" stroke-width="3">
            <path d="m5 12 5 5L20 7" stroke-linecap="round" stroke-linejoin="round" />
          </svg>
        </span>
      </button>
    </div>

    <template v-if="mode === 'group'" #footer>
      <AppButton
        block
        :loading="creating"
        :disabled="!groupName.trim() || selected.length === 0"
        @click="createGroup"
      >
        Create group ({{ selected.length }})
      </AppButton>
    </template>
  </AppModal>
</template>
