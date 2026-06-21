<script setup lang="ts">
defineProps<{ names: string[] }>()
</script>

<template>
  <div v-if="names.length" class="flex items-center gap-2 text-sm text-muted">
    <span class="flex items-end gap-1 pb-0.5">
      <span
        v-for="d in 3"
        :key="d"
        class="size-1.5 rounded-full bg-accent"
        :style="{ animation: `typing-bounce 1.2s ${(d - 1) * 0.16}s infinite ease-in-out` }"
      />
    </span>
    <span class="truncate">
      {{ names.length === 1 ? `${names[0]} is typing` : `${names.length} people are typing` }}
    </span>
  </div>
</template>
