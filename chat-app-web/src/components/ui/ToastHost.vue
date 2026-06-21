<script setup lang="ts">
import { useNotificationStore } from '@/stores/notification.store'

const notifications = useNotificationStore()
</script>

<template>
  <div class="pointer-events-none fixed inset-x-0 bottom-4 z-[60] flex flex-col items-center gap-2 px-4">
    <TransitionGroup name="toast">
      <div
        v-for="t in notifications.toasts"
        :key="t.id"
        class="pointer-events-auto flex items-center gap-3 rounded-xl border px-4 py-3 text-sm font-medium shadow-xl backdrop-blur"
        :class="[
          t.kind === 'error'
            ? 'border-danger/30 bg-danger/10 text-danger'
            : t.kind === 'success'
              ? 'border-online/30 bg-online/10 text-online'
              : 'border-border bg-surface text-ink',
        ]"
        @click="notifications.dismiss(t.id)"
      >
        <span>{{ t.message }}</span>
      </div>
    </TransitionGroup>
  </div>
</template>

<style scoped>
.toast-enter-active,
.toast-leave-active {
  transition: all 0.25s cubic-bezier(0.22, 1, 0.36, 1);
}
.toast-enter-from,
.toast-leave-to {
  opacity: 0;
  transform: translateY(12px) scale(0.96);
}
</style>
