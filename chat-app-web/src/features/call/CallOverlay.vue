<script setup lang="ts">
import { computed, ref, watchEffect, onUnmounted } from 'vue'
import AppAvatar from '@/components/ui/AppAvatar.vue'
import { useCallStore } from '@/stores/call.store'
import { useWebRTC } from '@/composables/useWebRTC'

const call = useCallStore()
const rtc = useWebRTC()

const remoteVideo = ref<HTMLVideoElement>()
const localVideo = ref<HTMLVideoElement>()

watchEffect(() => {
  if (remoteVideo.value) remoteVideo.value.srcObject = call.remoteStream
})
watchEffect(() => {
  if (localVideo.value) localVideo.value.srcObject = call.localStream
})

// Live call duration
const now = ref(Date.now())
const timer = setInterval(() => (now.value = Date.now()), 1000)
onUnmounted(() => clearInterval(timer))

const duration = computed(() => {
  if (!call.startedAt) return ''
  const s = Math.floor((now.value - call.startedAt) / 1000)
  return `${String(Math.floor(s / 60)).padStart(2, '0')}:${String(s % 60).padStart(2, '0')}`
})

const statusLabel = computed(() => {
  switch (call.status) {
    case 'outgoing': return 'Calling…'
    case 'connecting': return 'Connecting…'
    case 'active': return duration.value || 'Connected'
    default: return ''
  }
})
</script>

<template>
  <!-- Incoming call prompt -->
  <div
    v-if="call.status === 'incoming'"
    class="fixed inset-x-0 top-6 z-[70] flex justify-center px-4"
  >
    <div class="animate-pop-in flex w-full max-w-sm items-center gap-3 rounded-2xl border border-border bg-surface p-4 shadow-2xl">
      <AppAvatar :name="call.peerName" :user-id="call.peerUserId" :size="52" />
      <div class="min-w-0 flex-1">
        <p class="truncate font-semibold text-ink">{{ call.peerName }}</p>
        <p class="text-sm text-muted">Incoming {{ call.media }} call…</p>
      </div>
      <button
        class="grid size-11 place-items-center rounded-full bg-danger text-white transition hover:opacity-90"
        aria-label="Decline"
        @click="rtc.rejectCall()"
      >
        <svg viewBox="0 0 24 24" class="size-5 rotate-[135deg]" fill="currentColor"><path d="M6.6 10.8a15 15 0 0 0 6.6 6.6l2.2-2.2a1 1 0 0 1 1-.24 11 11 0 0 0 3.5.56 1 1 0 0 1 1 1V20a1 1 0 0 1-1 1A17 17 0 0 1 3 4a1 1 0 0 1 1-1h3.5a1 1 0 0 1 1 1c0 1.2.2 2.4.56 3.5a1 1 0 0 1-.24 1Z"/></svg>
      </button>
      <button
        class="grid size-11 place-items-center rounded-full bg-online text-white transition hover:opacity-90"
        aria-label="Accept"
        @click="rtc.acceptCall()"
      >
        <svg viewBox="0 0 24 24" class="size-5" fill="currentColor"><path d="M6.6 10.8a15 15 0 0 0 6.6 6.6l2.2-2.2a1 1 0 0 1 1-.24 11 11 0 0 0 3.5.56 1 1 0 0 1 1 1V20a1 1 0 0 1-1 1A17 17 0 0 1 3 4a1 1 0 0 1 1-1h3.5a1 1 0 0 1 1 1c0 1.2.2 2.4.56 3.5a1 1 0 0 1-.24 1Z"/></svg>
      </button>
    </div>
  </div>

  <!-- Active / outgoing call -->
  <div
    v-else-if="call.inCall"
    class="fixed inset-0 z-[70] flex flex-col bg-[#0b0d11] text-white"
  >
    <!-- Video stage -->
    <div class="relative flex flex-1 items-center justify-center overflow-hidden">
      <video
        v-show="call.isVideo && call.remoteStream"
        ref="remoteVideo"
        autoplay
        playsinline
        class="h-full w-full object-cover"
      />

      <!-- Audio call / no remote video yet: show peer identity -->
      <div v-if="!call.isVideo || !call.remoteStream" class="flex flex-col items-center gap-4">
        <AppAvatar :name="call.peerName" :user-id="call.peerUserId" :size="120" />
        <div class="text-center">
          <p class="font-display text-2xl font-bold">{{ call.peerName }}</p>
          <p class="mt-1 text-white/70">{{ statusLabel }}</p>
        </div>
      </div>

      <!-- Status pill (video mode) -->
      <div
        v-if="call.isVideo && call.remoteStream"
        class="absolute top-5 left-1/2 -translate-x-1/2 rounded-full bg-black/40 px-4 py-1.5 text-sm font-medium backdrop-blur"
      >
        {{ call.peerName }} · {{ statusLabel }}
      </div>

      <!-- Local PiP -->
      <video
        v-show="call.isVideo"
        ref="localVideo"
        autoplay
        playsinline
        muted
        class="absolute right-4 bottom-4 aspect-video w-40 rounded-xl border border-white/20 object-cover shadow-xl"
      />
    </div>

    <!-- Controls -->
    <div class="flex items-center justify-center gap-4 py-8">
      <button
        class="grid size-14 place-items-center rounded-full transition"
        :class="call.muted ? 'bg-white text-[#0b0d11]' : 'bg-white/15 hover:bg-white/25'"
        aria-label="Toggle mute"
        @click="rtc.toggleMute()"
      >
        <svg v-if="!call.muted" viewBox="0 0 24 24" class="size-6" fill="currentColor"><path d="M12 14a3 3 0 0 0 3-3V6a3 3 0 0 0-6 0v5a3 3 0 0 0 3 3Z"/><path d="M19 11a7 7 0 0 1-14 0H3a9 9 0 0 0 8 8.94V23h2v-3.06A9 9 0 0 0 21 11Z"/></svg>
        <svg v-else viewBox="0 0 24 24" class="size-6" fill="none" stroke="currentColor" stroke-width="2"><path d="M9 9v2a3 3 0 0 0 5 2.5M15 11V6a3 3 0 0 0-5.8-1M3 3l18 18M5 11a7 7 0 0 0 10 6.3M12 19v4" stroke-linecap="round"/></svg>
      </button>

      <button
        v-if="call.isVideo"
        class="grid size-14 place-items-center rounded-full transition"
        :class="call.cameraOff ? 'bg-white text-[#0b0d11]' : 'bg-white/15 hover:bg-white/25'"
        aria-label="Toggle camera"
        @click="rtc.toggleCamera()"
      >
        <svg viewBox="0 0 24 24" class="size-6" fill="currentColor"><path d="M17 10.5V7a1 1 0 0 0-1-1H4a1 1 0 0 0-1 1v10a1 1 0 0 0 1 1h12a1 1 0 0 0 1-1v-3.5l4 4v-11l-4 4Z"/></svg>
      </button>

      <button
        class="grid size-16 place-items-center rounded-full bg-danger text-white transition hover:opacity-90 active:scale-95"
        aria-label="Hang up"
        @click="rtc.hangUp()"
      >
        <svg viewBox="0 0 24 24" class="size-7 rotate-[135deg]" fill="currentColor"><path d="M6.6 10.8a15 15 0 0 0 6.6 6.6l2.2-2.2a1 1 0 0 1 1-.24 11 11 0 0 0 3.5.56 1 1 0 0 1 1 1V20a1 1 0 0 1-1 1A17 17 0 0 1 3 4a1 1 0 0 1 1-1h3.5a1 1 0 0 1 1 1c0 1.2.2 2.4.56 3.5a1 1 0 0 1-.24 1Z"/></svg>
      </button>
    </div>
  </div>
</template>
