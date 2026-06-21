<script setup lang="ts">
import ThemeToggle from '@/components/ui/ThemeToggle.vue'
</script>

<template>
  <div class="grid min-h-dvh lg:grid-cols-[1.05fr_1fr]">
    <!-- Brand panel -->
    <aside
      class="relative hidden flex-col justify-between overflow-hidden p-12 text-white lg:flex"
      style="background: radial-gradient(120% 120% at 0% 0%, #ff7a59 0%, #e64a2e 38%, #7a2417 100%)"
    >
      <div
        class="pointer-events-none absolute inset-0 opacity-25"
        style="
          background-image: radial-gradient(circle at 1px 1px, rgba(255, 255, 255, 0.5) 1px, transparent 0);
          background-size: 22px 22px;
        "
      />
      <div class="relative flex items-center gap-2.5">
        <div class="grid size-9 place-items-center rounded-xl bg-white/15 backdrop-blur">
          <svg viewBox="0 0 24 24" class="size-5" fill="currentColor">
            <path d="M12 2C7 2 3 5.6 3 10c0 2.4 1.2 4.6 3.2 6L5 21l4.6-2.2c.8.13 1.6.2 2.4.2 5 0 9-3.6 9-8s-4-9-9-9Z" />
          </svg>
        </div>
        <span class="font-display text-xl font-bold tracking-tight">Ember</span>
      </div>

      <div class="relative max-w-md">
        <h1 class="font-display text-5xl leading-[1.05] font-bold tracking-tight">
          Conversations that feel close.
        </h1>
        <p class="mt-5 text-lg text-white/80">
          Real-time messaging, presence, and read receipts — wrapped in a warm, focused interface.
        </p>
      </div>

      <p class="relative text-sm text-white/60">Built on Spring Boot · Vue 3 · WebSocket</p>
    </aside>

    <!-- Form panel -->
    <main class="relative flex items-center justify-center bg-bg px-6 py-12">
      <div class="absolute top-5 right-5"><ThemeToggle /></div>
      <div class="w-full max-w-sm">
        <slot />
      </div>
    </main>
  </div>
</template>
