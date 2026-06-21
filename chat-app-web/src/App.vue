<script setup lang="ts">
import { RouterView } from 'vue-router'
import ToastHost from '@/components/ui/ToastHost.vue'
import { useTheme } from '@/composables/useTheme'

// Initialise theme (reads persisted preference / system) before first paint.
useTheme()
</script>

<template>
  <RouterView />
  <ToastHost />
</template>
