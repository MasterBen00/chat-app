<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import AppAvatar from '@/components/ui/AppAvatar.vue'
import AppButton from '@/components/ui/AppButton.vue'
import { conversationApi } from '@/api/conversation.api'
import { userApi } from '@/api/user.api'
import { errorMessage } from '@/api/http'
import { useAuthStore } from '@/stores/auth.store'
import { useChatStore } from '@/stores/chat.store'
import { useUserStore } from '@/stores/user.store'
import { useNotificationStore } from '@/stores/notification.store'
import { conversationAvatar, conversationTitle, otherMember } from '@/utils/conversation'
import { formatLastSeen } from '@/utils/format'
import type { User } from '@/types'

const emit = defineEmits<{ close: [] }>()
const auth = useAuthStore()
const chat = useChatStore()
const userStore = useUserStore()
const notify = useNotificationStore()

const conv = computed(() => chat.activeConversation)
const meId = computed(() => auth.user?.id)
const title = computed(() => (conv.value ? conversationTitle(conv.value, meId.value) : ''))
const avatar = computed(() =>
  conv.value ? conversationAvatar(conv.value, meId.value) : { src: null, name: '', userId: null },
)
const isGroup = computed(() => conv.value?.type === 'GROUP')
const myRole = computed(() => conv.value?.members.find((m) => m.userId === meId.value)?.role)
const isAdmin = computed(() => myRole.value === 'OWNER' || myRole.value === 'ADMIN')
const other = computed(() => (conv.value ? otherMember(conv.value, meId.value) : undefined))

const renaming = ref(false)
const nameDraft = ref('')
const blocked = ref(false)
const adding = ref(false)
const addQuery = ref('')
let addDebounce: ReturnType<typeof setTimeout> | null = null

onMounted(refreshBlock)
watch(() => conv.value?.id, refreshBlock)

async function refreshBlock() {
  if (conv.value?.type !== 'DIRECT' || !other.value) return
  try {
    const list = await userApi.blocks()
    blocked.value = list.some((u) => u.id === other.value!.userId)
  } catch {
    /* ignore */
  }
}

async function saveRename() {
  renaming.value = false
  if (!conv.value || !nameDraft.value.trim() || nameDraft.value.trim() === conv.value.name) return
  try {
    const updated = await conversationApi.update(conv.value.id, { name: nameDraft.value.trim() })
    chat.upsertConversation(updated)
  } catch (err) {
    notify.error(errorMessage(err))
  }
}

async function leave() {
  if (!conv.value || !confirm('Leave this conversation?')) return
  const id = conv.value.id
  try {
    await conversationApi.leave(id)
    chat.conversations = chat.conversations.filter((c) => c.id !== id)
    chat.activeId = null
    emit('close')
  } catch (err) {
    notify.error(errorMessage(err))
  }
}

async function removeMember(userId: string) {
  if (!conv.value) return
  try {
    await conversationApi.removeMember(conv.value.id, userId)
    chat.upsertConversation(await conversationApi.get(conv.value.id))
  } catch (err) {
    notify.error(errorMessage(err))
  }
}

async function toggleMute() {
  if (!conv.value) return
  try {
    chat.upsertConversation(await conversationApi.setMuted(conv.value.id, !conv.value.muted))
  } catch (err) {
    notify.error(errorMessage(err))
  }
}

async function toggleBlock() {
  if (!other.value) return
  try {
    if (blocked.value) await userApi.unblock(other.value.userId)
    else await userApi.block(other.value.userId)
    blocked.value = !blocked.value
    notify.success(blocked.value ? 'User blocked.' : 'User unblocked.')
  } catch (err) {
    notify.error(errorMessage(err))
  }
}

watch(addQuery, (q) => {
  if (addDebounce) clearTimeout(addDebounce)
  addDebounce = setTimeout(() => userStore.search(q), 250)
})
const addCandidates = computed(() =>
  userStore.searchResults.filter(
    (u) => u.id !== meId.value && !conv.value?.members.some((m) => m.userId === u.id),
  ),
)
async function addMember(u: User) {
  if (!conv.value) return
  try {
    chat.upsertConversation(await conversationApi.addMembers(conv.value.id, [u.id]))
    addQuery.value = ''
    adding.value = false
  } catch (err) {
    notify.error(errorMessage(err))
  }
}

const inputClass =
  'w-full rounded-xl border border-border bg-surface-2 px-3 py-2 text-sm text-ink outline-none transition focus:border-accent focus:ring-2 focus:ring-accent/20'
</script>

<template>
  <div v-if="conv" class="flex h-full flex-col bg-surface">
    <header class="flex items-center justify-between border-b border-border px-4 py-3">
      <h2 class="font-display font-semibold text-ink">Details</h2>
      <button
        class="grid size-8 place-items-center rounded-lg text-muted hover:bg-surface-2 hover:text-ink"
        aria-label="Close details"
        @click="emit('close')"
      >
        <svg viewBox="0 0 24 24" class="size-5" fill="none" stroke="currentColor" stroke-width="2">
          <path d="m6 6 12 12M18 6 6 18" stroke-linecap="round" />
        </svg>
      </button>
    </header>

    <div class="min-h-0 flex-1 overflow-y-auto p-5">
      <div class="flex flex-col items-center text-center">
        <AppAvatar
          :src="avatar.src"
          :name="avatar.name"
          :user-id="avatar.userId"
          :size="84"
          :presence="!isGroup"
        />
        <div v-if="isGroup && isAdmin && renaming" class="mt-3 w-full">
          <input v-model="nameDraft" :class="inputClass" @keydown.enter="saveRename" @blur="saveRename" />
        </div>
        <h3 v-else class="mt-3 font-display text-xl font-bold text-ink">{{ title }}</h3>
        <button
          v-if="isGroup && isAdmin && !renaming"
          class="mt-1 text-xs font-semibold text-accent hover:underline"
          @click="((renaming = true), (nameDraft = conv.name ?? ''))"
        >
          Rename
        </button>
        <p v-if="!isGroup && other" class="mt-1 text-sm text-muted">@{{ other.username }}</p>
        <p v-if="!isGroup && other" class="text-xs text-faint">
          {{ userStore.isOnline(other.userId) ? 'online' : formatLastSeen(userStore.lastSeen(other.userId)) }}
        </p>
        <p v-if="conv.description" class="mt-3 text-sm text-muted">{{ conv.description }}</p>
      </div>

      <!-- Settings -->
      <div class="mt-6">
        <button
          class="flex w-full items-center justify-between rounded-xl px-2 py-2.5 transition hover:bg-surface-2"
          @click="toggleMute"
        >
          <span class="text-sm font-medium text-ink">Mute notifications</span>
          <span
            class="relative h-5 w-9 rounded-full transition"
            :class="conv.muted ? 'bg-accent' : 'bg-border'"
          >
            <span
              class="absolute top-0.5 size-4 rounded-full bg-white transition-all"
              :class="conv.muted ? 'left-4' : 'left-0.5'"
            />
          </span>
        </button>
      </div>

      <!-- Members (group) -->
      <div v-if="isGroup" class="mt-6">
        <div class="mb-2 flex items-center justify-between">
          <h4 class="text-xs font-semibold tracking-wide text-muted uppercase">
            {{ conv.members.length }} members
          </h4>
          <button
            v-if="isAdmin"
            class="text-xs font-semibold text-accent hover:underline"
            @click="adding = !adding"
          >
            {{ adding ? 'Done' : 'Add people' }}
          </button>
        </div>

        <div v-if="adding" class="mb-3">
          <input v-model="addQuery" :class="inputClass" placeholder="Search people to add…" />
          <div v-if="addCandidates.length" class="mt-1 space-y-1">
            <button
              v-for="u in addCandidates"
              :key="u.id"
              class="flex w-full items-center gap-2 rounded-lg p-1.5 text-left hover:bg-surface-2"
              @click="addMember(u)"
            >
              <AppAvatar :src="u.profilePicture" :name="u.displayName" :user-id="u.id" :size="30" />
              <span class="truncate text-sm text-ink">{{ u.displayName }}</span>
            </button>
          </div>
        </div>

        <ul class="space-y-1">
          <li
            v-for="m in conv.members"
            :key="m.userId"
            class="group flex items-center gap-2.5 rounded-xl px-2 py-1.5 hover:bg-surface-2"
          >
            <AppAvatar
              :src="m.profilePicture"
              :name="m.displayName"
              :user-id="m.userId"
              :size="36"
              presence
            />
            <div class="min-w-0 flex-1">
              <p class="truncate text-sm font-medium text-ink">
                {{ m.displayName }}
                <span v-if="m.userId === meId" class="text-faint">(you)</span>
              </p>
              <p class="truncate text-xs text-muted">@{{ m.username }}</p>
            </div>
            <span
              v-if="m.role !== 'MEMBER'"
              class="rounded-md bg-accent/10 px-1.5 py-0.5 text-[10px] font-bold tracking-wide text-accent uppercase"
            >
              {{ m.role }}
            </span>
            <button
              v-if="isAdmin && m.userId !== meId && m.role !== 'OWNER'"
              class="text-faint opacity-0 transition group-hover:opacity-100 hover:text-danger"
              aria-label="Remove member"
              @click="removeMember(m.userId)"
            >
              <svg viewBox="0 0 24 24" class="size-4" fill="none" stroke="currentColor" stroke-width="2">
                <path d="m6 6 12 12M18 6 6 18" stroke-linecap="round" />
              </svg>
            </button>
          </li>
        </ul>
      </div>
    </div>

    <!-- Actions -->
    <footer class="space-y-2 border-t border-border p-4">
      <AppButton v-if="!isGroup && other" variant="danger" block @click="toggleBlock">
        {{ blocked ? 'Unblock user' : 'Block user' }}
      </AppButton>
      <AppButton v-if="isGroup" variant="danger" block @click="leave">Leave group</AppButton>
    </footer>
  </div>
</template>
