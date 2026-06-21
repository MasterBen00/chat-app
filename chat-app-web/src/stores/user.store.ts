import { defineStore } from 'pinia'
import { reactive, ref } from 'vue'
import { userApi } from '@/api/user.api'
import type { Presence, User } from '@/types'

interface PresenceState {
  online: boolean
  lastSeen: string | null
}

/**
 * User-directory + presence cache. Presence is seeded from the REST snapshot on
 * load and then kept live by USER_ONLINE / USER_OFFLINE events (see useWebSocket).
 */
export const useUserStore = defineStore('user', () => {
  const profiles = reactive<Record<string, User>>({})
  const presence = reactive<Record<string, PresenceState>>({})
  const searchResults = ref<User[]>([])
  const searching = ref(false)

  function cache(users: (User | null | undefined)[]) {
    users.forEach((u) => {
      if (u) profiles[u.id] = u
    })
  }

  async function search(q: string) {
    if (q.trim().length < 2) {
      searchResults.value = []
      return
    }
    searching.value = true
    try {
      const page = await userApi.search(q.trim())
      searchResults.value = page.content
      cache(page.content)
    } finally {
      searching.value = false
    }
  }

  async function loadPresence(userIds: string[]) {
    const ids = [...new Set(userIds)].filter(Boolean)
    if (!ids.length) return
    const result = await userApi.presence(ids)
    result.forEach(setPresence)
  }

  function setPresence(p: Presence) {
    presence[p.userId] = { online: p.online, lastSeen: p.lastSeen }
  }

  const isOnline = (userId: string) => presence[userId]?.online ?? false
  const lastSeen = (userId: string) => presence[userId]?.lastSeen ?? null

  return {
    profiles,
    presence,
    searchResults,
    searching,
    cache,
    search,
    loadPresence,
    setPresence,
    isOnline,
    lastSeen,
  }
})
