import { defineStore } from 'pinia'
import { ref } from 'vue'

export type ToastKind = 'info' | 'success' | 'error'

export interface Toast {
  id: number
  kind: ToastKind
  message: string
}

/**
 * In-app toasts. Architected as the local surface of the notification system;
 * the backend push/web-notification interfaces (Phase 1) would feed in here later.
 */
export const useNotificationStore = defineStore('notification', () => {
  const toasts = ref<Toast[]>([])
  let seq = 0

  function push(message: string, kind: ToastKind = 'info', ttl = 4000) {
    const id = ++seq
    toasts.value.push({ id, kind, message })
    if (ttl > 0) {
      setTimeout(() => dismiss(id), ttl)
    }
  }

  function dismiss(id: number) {
    toasts.value = toasts.value.filter((t) => t.id !== id)
  }

  const error = (m: string) => push(m, 'error', 6000)
  const success = (m: string) => push(m, 'success')
  const info = (m: string) => push(m, 'info')

  // --- Browser (desktop) notifications ---

  function requestDesktopPermission() {
    if ('Notification' in window && Notification.permission === 'default') {
      Notification.requestPermission().catch(() => undefined)
    }
  }

  /** Show an OS notification when the tab is backgrounded; clicking it refocuses. */
  function desktop(title: string, body: string) {
    if (!('Notification' in window) || Notification.permission !== 'granted') return
    if (document.visibilityState === 'visible') return
    try {
      const n = new Notification(title, { body })
      n.onclick = () => {
        window.focus()
        n.close()
      }
    } catch {
      /* some browsers throw if constructed without a service worker — ignore */
    }
  }

  return { toasts, push, dismiss, error, success, info, requestDesktopPermission, desktop }
})
