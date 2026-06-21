<script setup lang="ts">
import { onMounted, onUnmounted } from 'vue'

const props = defineProps<{ title?: string }>()
const emit = defineEmits<{ close: [] }>()
void props

function onKey(e: KeyboardEvent) {
  if (e.key === 'Escape') emit('close')
}
onMounted(() => document.addEventListener('keydown', onKey))
onUnmounted(() => document.removeEventListener('keydown', onKey))
</script>

<template>
  <div
    class="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4 backdrop-blur-sm"
    @click.self="emit('close')"
  >
    <div
      class="animate-pop-in w-full max-w-md overflow-hidden rounded-2xl border border-border bg-surface shadow-2xl"
    >
      <header
        v-if="title || $slots.header"
        class="flex items-center justify-between border-b border-border px-5 py-4"
      >
        <h2 class="font-display text-lg font-semibold text-ink">
          <slot name="header">{{ title }}</slot>
        </h2>
        <button
          class="rounded-lg p-1 text-muted transition hover:bg-surface-2 hover:text-ink"
          @click="emit('close')"
          aria-label="Close"
        >
          <svg viewBox="0 0 24 24" class="size-5" fill="none" stroke="currentColor" stroke-width="2">
            <path d="m6 6 12 12M18 6 6 18" stroke-linecap="round" />
          </svg>
        </button>
      </header>
      <div class="p-5"><slot /></div>
      <footer v-if="$slots.footer" class="border-t border-border px-5 py-4">
        <slot name="footer" />
      </footer>
    </div>
  </div>
</template>
