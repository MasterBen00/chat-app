import { callApi } from '@/api/call.api'
import { useCallStore } from '@/stores/call.store'
import { useUserStore } from '@/stores/user.store'
import { useNotificationStore } from '@/stores/notification.store'
import { useWebSocket } from '@/composables/useWebSocket'
import type { CallMedia, CallSignal, CallSignalType, IceServer } from '@/types'

let pc: RTCPeerConnection | null = null
let iceServers: IceServer[] | null = null
let initialized = false

/**
 * 1:1 WebRTC calling. Media is peer-to-peer; only SDP/ICE traverse the server
 * (via the STOMP signaling relay). Drives the call store through its lifecycle.
 */
export function useWebRTC() {
  const call = useCallStore()
  const users = useUserStore()
  const notify = useNotificationStore()
  const ws = useWebSocket()

  if (!initialized) {
    initialized = true
    ws.onCallSignal(handleSignal)
  }

  async function getIceServers(): Promise<IceServer[]> {
    if (!iceServers) {
      iceServers = await callApi.iceServers().catch(() => [
        { urls: ['stun:stun.l.google.com:19302'] },
      ])
    }
    return iceServers
  }

  async function startCall(conversationId: string, peerUserId: string, peerName: string, media: CallMedia) {
    if (call.inCall) return
    call.status = 'outgoing'
    call.callId = crypto.randomUUID()
    call.conversationId = conversationId
    call.peerUserId = peerUserId
    call.peerName = peerName
    call.media = media
    call.isCaller = true

    try {
      await openMedia(media)
      await createPeer()
      const offer = await pc!.createOffer()
      await pc!.setLocalDescription(offer)
      signal('OFFER', { media, sdp: offer.sdp })
    } catch (err) {
      notify.error('Could not start the call (camera/mic permission?).')
      teardown()
    }
  }

  async function acceptCall() {
    const offer = call.pendingOffer
    if (!offer) return
    call.status = 'connecting'
    try {
      await openMedia(call.media)
      await createPeer()
      await pc!.setRemoteDescription({ type: 'offer', sdp: offer.sdp ?? '' })
      const answer = await pc!.createAnswer()
      await pc!.setLocalDescription(answer)
      signal('ANSWER', { sdp: answer.sdp })
      call.pendingOffer = null
    } catch {
      notify.error('Could not answer the call.')
      hangUp()
    }
  }

  function rejectCall() {
    signal('REJECT')
    teardown()
  }

  function hangUp() {
    if (call.callId) signal(call.status === 'outgoing' ? 'CANCEL' : 'END')
    teardown()
  }

  function toggleMute() {
    call.muted = !call.muted
    call.localStream?.getAudioTracks().forEach((t) => (t.enabled = !call.muted))
  }

  function toggleCamera() {
    call.cameraOff = !call.cameraOff
    call.localStream?.getVideoTracks().forEach((t) => (t.enabled = !call.cameraOff))
  }

  // ----------------------------------------------------------------- internals

  async function openMedia(media: CallMedia) {
    call.localStream = await navigator.mediaDevices.getUserMedia({
      audio: true,
      video: media === 'video',
    })
  }

  async function createPeer() {
    const servers: RTCIceServer[] = (await getIceServers()).map((s) => ({
      urls: s.urls,
      username: s.username ?? undefined,
      credential: s.credential ?? undefined,
    }))
    pc = new RTCPeerConnection({ iceServers: servers })
    call.localStream?.getTracks().forEach((track) => pc!.addTrack(track, call.localStream!))

    pc.onicecandidate = (e) => {
      if (e.candidate) signal('ICE', { candidate: JSON.stringify(e.candidate.toJSON()) })
    }
    pc.ontrack = (e) => {
      call.remoteStream = e.streams[0] ?? null
    }
    pc.onconnectionstatechange = () => {
      const state = pc?.connectionState
      if (state === 'connected') {
        call.status = 'active'
        call.startedAt ??= Date.now()
      } else if (state === 'failed' || state === 'disconnected' || state === 'closed') {
        if (call.inCall) teardown()
      }
    }
  }

  function signal(type: CallSignalType, extra: Partial<CallSignal> = {}) {
    if (!call.conversationId || !call.peerUserId) return
    ws.sendCallSignal(call.conversationId, {
      callId: call.callId ?? crypto.randomUUID(),
      type,
      to: call.peerUserId,
      ...extra,
    })
  }

  async function handleSignal(s: CallSignal) {
    switch (s.type) {
      case 'OFFER': {
        if (call.inCall) {
          // Busy — politely decline without disturbing the active call.
          ws.sendCallSignal(s.conversationId ?? '', {
            callId: s.callId,
            type: 'BUSY',
            to: s.from,
          })
          return
        }
        call.status = 'incoming'
        call.callId = s.callId
        call.conversationId = s.conversationId ?? null
        call.peerUserId = s.from ?? null
        call.peerName = (s.from && users.profiles[s.from]?.displayName) || 'Incoming call'
        call.media = (s.media as CallMedia) ?? 'video'
        call.isCaller = false
        call.pendingOffer = s
        break
      }
      case 'ANSWER':
        if (pc && call.isCaller) {
          await pc.setRemoteDescription({ type: 'answer', sdp: s.sdp ?? '' })
        }
        break
      case 'ICE':
        if (pc && s.candidate) {
          try {
            await pc.addIceCandidate(JSON.parse(s.candidate))
          } catch {
            /* candidate may arrive before remote description; browsers buffer */
          }
        }
        break
      case 'REJECT':
        notify.info(`${call.peerName} declined the call`)
        teardown()
        break
      case 'BUSY':
        notify.info(`${call.peerName} is busy`)
        teardown()
        break
      case 'CANCEL':
      case 'END':
        teardown()
        break
    }
  }

  function teardown() {
    call.localStream?.getTracks().forEach((t) => t.stop())
    if (pc) {
      pc.onicecandidate = null
      pc.ontrack = null
      pc.onconnectionstatechange = null
      pc.close()
      pc = null
    }
    call.reset()
  }

  return { startCall, acceptCall, rejectCall, hangUp, toggleMute, toggleCamera }
}
