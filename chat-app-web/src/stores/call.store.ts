import { defineStore } from 'pinia'
import { computed, ref, shallowRef } from 'vue'
import type { CallMedia, CallSignal } from '@/types'

export type CallStatus = 'idle' | 'outgoing' | 'incoming' | 'connecting' | 'active' | 'ended'

/**
 * Holds call UI state and the media streams. The transitions and peer-connection
 * plumbing live in the useWebRTC composable; this store is the reactive surface
 * the call UI binds to. Streams use shallowRef so Vue never proxies MediaStream.
 */
export const useCallStore = defineStore('call', () => {
  const status = ref<CallStatus>('idle')
  const callId = ref<string | null>(null)
  const conversationId = ref<string | null>(null)
  const peerUserId = ref<string | null>(null)
  const peerName = ref<string>('')
  const media = ref<CallMedia>('video')
  const isCaller = ref(false)
  const muted = ref(false)
  const cameraOff = ref(false)
  const startedAt = ref<number | null>(null)

  const localStream = shallowRef<MediaStream | null>(null)
  const remoteStream = shallowRef<MediaStream | null>(null)
  const pendingOffer = shallowRef<CallSignal | null>(null)

  const inCall = computed(() => status.value !== 'idle' && status.value !== 'ended')
  const isVideo = computed(() => media.value === 'video')

  function reset() {
    status.value = 'idle'
    callId.value = null
    conversationId.value = null
    peerUserId.value = null
    peerName.value = ''
    isCaller.value = false
    muted.value = false
    cameraOff.value = false
    startedAt.value = null
    localStream.value = null
    remoteStream.value = null
    pendingOffer.value = null
  }

  return {
    status,
    callId,
    conversationId,
    peerUserId,
    peerName,
    media,
    isCaller,
    muted,
    cameraOff,
    startedAt,
    localStream,
    remoteStream,
    pendingOffer,
    inCall,
    isVideo,
    reset,
  }
})
