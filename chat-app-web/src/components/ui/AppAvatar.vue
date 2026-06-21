<script setup lang="ts">
import { computed } from 'vue'
import { useUserStore } from '@/stores/user.store'

const props = withDefaults(
  defineProps<{
    name?: string | null
    src?: string | null
    userId?: string | null
    size?: number
    presence?: boolean
  }>(),
  { size: 40, presence: false },
)

const userStore = useUserStore()

const initials = computed(() => {
  const n = (props.name ?? '?').trim()
  if (!n) return '?'
  const parts = n.split(/\s+/)
  return (parts.length > 1 ? parts[0]![0]! + parts[1]![0]! : n.slice(0, 2)).toUpperCase()
})

// Deterministic warm hue derived from the name/id so avatars are stable & distinct.
const hue = computed(() => {
  const seed = (props.userId ?? props.name ?? '?')
  let h = 0
  for (let i = 0; i < seed.length; i++) h = (h * 31 + seed.charCodeAt(i)) % 360
  return h
})

const online = computed(() => (props.userId ? userStore.isOnline(props.userId) : false))
const dotSize = computed(() => Math.max(9, Math.round(props.size * 0.28)))
</script>

<template>
  <span class="relative inline-flex shrink-0" :style="{ width: `${size}px`, height: `${size}px` }">
    <img
      v-if="src"
      :src="src"
      :alt="name ?? ''"
      class="size-full rounded-full object-cover ring-1 ring-border"
    />
    <span
      v-else
      class="flex size-full items-center justify-center rounded-full font-semibold text-white ring-1 ring-black/10"
      :style="{
        fontSize: `${size * 0.38}px`,
        background: `linear-gradient(135deg, hsl(${hue} 70% 52%), hsl(${(hue + 32) % 360} 74% 44%))`,
      }"
    >
      {{ initials }}
    </span>
    <span
      v-if="presence && online"
      class="online-dot absolute right-0 bottom-0 rounded-full border-2 border-surface bg-online"
      :style="{ width: `${dotSize}px`, height: `${dotSize}px` }"
    />
  </span>
</template>
