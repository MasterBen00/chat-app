<script setup lang="ts">
withDefaults(
  defineProps<{
    variant?: 'primary' | 'ghost' | 'subtle' | 'danger'
    type?: 'button' | 'submit'
    disabled?: boolean
    loading?: boolean
    block?: boolean
  }>(),
  { variant: 'primary', type: 'button', disabled: false, loading: false, block: false },
)
</script>

<template>
  <button
    :type="type"
    :disabled="disabled || loading"
    class="inline-flex items-center justify-center gap-2 rounded-xl px-4 py-2.5 text-sm font-semibold tracking-tight transition-all duration-150 active:scale-[0.97] disabled:cursor-not-allowed disabled:opacity-50"
    :class="[
      block ? 'w-full' : '',
      variant === 'primary'
        ? 'bg-accent text-accent-contrast shadow-lg shadow-accent/25 hover:bg-accent-strong'
        : '',
      variant === 'ghost'
        ? 'text-ink hover:bg-surface-2 border border-border'
        : '',
      variant === 'subtle' ? 'text-muted hover:text-ink hover:bg-surface-2' : '',
      variant === 'danger'
        ? 'bg-danger/10 text-danger hover:bg-danger/20 border border-danger/30'
        : '',
    ]"
  >
    <span
      v-if="loading"
      class="size-4 animate-spin rounded-full border-2 border-current border-t-transparent"
    />
    <slot />
  </button>
</template>
