<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import ConversationList from '@/features/conversations/ConversationList.vue'
import ChatView from '@/features/chat/ChatView.vue'
import ConversationDetails from '@/features/details/ConversationDetails.vue'
import CallOverlay from '@/features/call/CallOverlay.vue'
import OnboardingGuide from '@/features/onboarding/OnboardingGuide.vue'
import { useChatStore } from '@/stores/chat.store'
import { useUserStore } from '@/stores/user.store'
import { useAuthStore } from '@/stores/auth.store'
import { useNotificationStore } from '@/stores/notification.store'
import { useWebSocket } from '@/composables/useWebSocket'
import { userApi } from '@/api/user.api'

const chat = useChatStore()
const userStore = useUserStore()
const auth = useAuthStore()
const notify = useNotificationStore()
const ws = useWebSocket()

const showDetails = ref(false)
const emailVerified = ref(true)

onMounted(async () => {
  notify.requestDesktopPermission()
  ws.connect()
  await chat.loadConversations()
  // Load the full profile (email + verification state) and show a banner if unverified.
  try {
    const me = await userApi.me()
    auth.user = me
    emailVerified.value = me.emailVerified
  } catch {
    /* non-fatal */
  }
})

async function resendVerification() {
  try {
    await userApi.resendVerification()
    notify.success('Verification email sent.')
  } catch {
    notify.error('Could not resend verification email.')
  }
}

// Subscribe to every conversation topic + refresh presence whenever the list changes.
watch(
  () => chat.conversations.map((c) => c.id).join(','),
  () => {
    ws.syncConversations(chat.conversations.map((c) => c.id))
    userStore.loadPresence(chat.conversations.flatMap((c) => c.members.map((m) => m.userId)))
  },
  { immediate: true },
)

// Backfill after a reconnect (REST is source of truth, WS is the live delta).
const initialEpoch = ws.connectionEpoch.value
watch(
  () => ws.connectionEpoch.value,
  (epoch) => {
    if (epoch > initialEpoch) chat.loadConversations()
  },
)

// Close the details drawer when switching conversations on small screens.
watch(() => chat.activeId, () => (showDetails.value = false))

onBeforeUnmount(() => ws.disconnect())
</script>

<template>
  <div class="flex h-dvh flex-col bg-bg">
    <!-- Email verification banner -->
    <div
      v-if="!emailVerified"
      class="flex items-center justify-center gap-3 bg-accent/10 px-4 py-2 text-center text-sm text-ink"
    >
      <span>Verify your email to secure your account.</span>
      <button class="font-semibold text-accent hover:underline" @click="resendVerification">
        Resend link
      </button>
    </div>

    <div class="flex min-h-0 flex-1 overflow-hidden">
    <!-- Left: conversation list -->
    <aside
      class="h-full w-full shrink-0 border-r border-border lg:w-[340px]"
      :class="chat.activeId ? 'hidden lg:block' : 'block'"
    >
      <ConversationList />
    </aside>

    <!-- Center: active chat -->
    <section
      class="h-full min-w-0 flex-1"
      :class="chat.activeId ? 'block' : 'hidden lg:block'"
    >
      <ChatView @toggle-details="showDetails = !showDetails" @back="chat.activeId = null" />
    </section>

    <!-- Mobile backdrop for details drawer -->
    <div
      v-if="showDetails && chat.activeConversation"
      class="fixed inset-0 z-30 bg-black/40 lg:hidden"
      @click="showDetails = false"
    />

    <!-- Right: conversation details (inline on desktop, drawer on mobile) -->
    <Transition name="details">
      <aside
        v-if="showDetails && chat.activeConversation"
        class="fixed inset-y-0 right-0 z-40 w-full max-w-sm border-l border-border shadow-2xl lg:static lg:z-auto lg:w-[360px] lg:shadow-none"
      >
        <ConversationDetails @close="showDetails = false" />
      </aside>
    </Transition>
    </div>

    <!-- Global call overlay (incoming prompt + in-call UI) -->
    <CallOverlay />

    <!-- First-run welcome tour -->
    <OnboardingGuide />
  </div>
</template>

<style scoped>
.details-enter-active,
.details-leave-active {
  transition: transform 0.25s cubic-bezier(0.22, 1, 0.36, 1);
}
.details-enter-from,
.details-leave-to {
  transform: translateX(100%);
}
</style>
