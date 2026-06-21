import { ref } from 'vue'
import { useWebSocket } from './useWebSocket'

/**
 * Debounced typing notifier. Emits TYPING_STARTED on first keystroke, then a
 * TYPING_STOPPED after a quiet period — keeping the wire chatter low while the
 * server-side Redis TTL provides the ultimate safety net.
 */
export function useTyping(conversationId: () => string | null) {
  const { sendTyping } = useWebSocket()
  const active = ref(false)
  let stopTimer: ReturnType<typeof setTimeout> | null = null

  function onInput() {
    const id = conversationId()
    if (!id) return
    if (!active.value) {
      active.value = true
      sendTyping(id, true)
    }
    if (stopTimer) clearTimeout(stopTimer)
    stopTimer = setTimeout(stop, 2500)
  }

  function stop() {
    const id = conversationId()
    if (active.value && id) {
      active.value = false
      sendTyping(id, false)
    }
    if (stopTimer) {
      clearTimeout(stopTimer)
      stopTimer = null
    }
  }

  return { onInput, stop }
}
