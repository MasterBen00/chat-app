<script setup lang="ts">
import { computed, ref } from 'vue'

const STORAGE_KEY = 'chat.onboarded'

interface Slide {
  emoji: string
  title: string
  body: string
}

const slides: Slide[] = [
  {
    emoji: '👋',
    title: 'Welcome to Ember',
    body: 'A warm, real-time messenger. Here’s a 20-second tour of what you can do.',
  },
  {
    emoji: '💬',
    title: 'Chat in real time',
    body: 'Send text, images, and files. Watch typing indicators, online status, and read receipts update live as you talk.',
  },
  {
    emoji: '👥',
    title: 'Direct messages & groups',
    body: 'Tap the “+” to start a one-to-one chat or create a group. Search for people by name to begin.',
  },
  {
    emoji: '📞',
    title: 'Voice & video calls',
    body: 'In any direct chat, use the phone and camera buttons at the top to start a call.',
  },
  {
    emoji: '🌙',
    title: 'Make it yours',
    body: 'Switch to dark mode, set your avatar, reply to or react with messages, and mute chats — all from your profile and the details panel.',
  },
]

const visible = ref(localStorage.getItem(STORAGE_KEY) !== '1')
const index = ref(0)
const slide = computed(() => slides[index.value]!)
const isLast = computed(() => index.value === slides.length - 1)

function next() {
  if (isLast.value) finish()
  else index.value++
}
function back() {
  if (index.value > 0) index.value--
}
function finish() {
  localStorage.setItem(STORAGE_KEY, '1')
  visible.value = false
}
</script>

<template>
  <Transition name="ob-fade">
    <div
      v-if="visible"
      class="fixed inset-0 z-[80] flex items-center justify-center bg-black/55 p-4 backdrop-blur-sm"
    >
      <div class="animate-pop-in w-full max-w-md overflow-hidden rounded-3xl border border-border bg-surface shadow-2xl">
        <!-- Banner -->
        <div
          class="relative flex h-40 items-center justify-center text-6xl"
          style="background: radial-gradient(120% 120% at 30% 20%, #ff7a59 0%, #e64a2e 45%, #7a2417 100%)"
        >
          <div
            class="pointer-events-none absolute inset-0 opacity-25"
            style="background-image: radial-gradient(circle at 1px 1px, rgba(255,255,255,.5) 1px, transparent 0); background-size: 22px 22px"
          />
          <Transition name="ob-slide" mode="out-in">
            <span :key="slide.emoji" class="relative drop-shadow">{{ slide.emoji }}</span>
          </Transition>
          <button
            class="absolute top-3 right-3 rounded-lg px-2 py-1 text-xs font-semibold text-white/80 transition hover:bg-white/15 hover:text-white"
            @click="finish"
          >
            Skip
          </button>
        </div>

        <!-- Copy -->
        <div class="px-7 pt-6 pb-5 text-center">
          <Transition name="ob-slide" mode="out-in">
            <div :key="slide.title">
              <h2 class="font-display text-2xl font-bold tracking-tight text-ink">{{ slide.title }}</h2>
              <p class="mt-2 text-sm leading-relaxed text-muted">{{ slide.body }}</p>
            </div>
          </Transition>
        </div>

        <!-- Dots -->
        <div class="flex items-center justify-center gap-1.5 pb-5">
          <button
            v-for="(s, i) in slides"
            :key="i"
            class="h-1.5 rounded-full transition-all"
            :class="i === index ? 'w-6 bg-accent' : 'w-1.5 bg-border hover:bg-faint'"
            :aria-label="`Go to step ${i + 1}`"
            @click="index = i"
          />
        </div>

        <!-- Actions -->
        <div class="flex items-center justify-between gap-3 border-t border-border px-7 py-4">
          <button
            class="text-sm font-medium text-muted transition hover:text-ink"
            :class="index === 0 ? 'invisible' : ''"
            @click="back"
          >
            Back
          </button>
          <button
            class="rounded-xl bg-accent px-5 py-2.5 text-sm font-semibold text-accent-contrast shadow-lg shadow-accent/25 transition hover:bg-accent-strong active:scale-[0.97]"
            @click="next"
          >
            {{ isLast ? 'Get started' : 'Next' }}
          </button>
        </div>
      </div>
    </div>
  </Transition>
</template>

<style scoped>
.ob-fade-enter-active,
.ob-fade-leave-active {
  transition: opacity 0.25s ease;
}
.ob-fade-enter-from,
.ob-fade-leave-to {
  opacity: 0;
}
.ob-slide-enter-active,
.ob-slide-leave-active {
  transition: all 0.2s cubic-bezier(0.22, 1, 0.36, 1);
}
.ob-slide-enter-from {
  opacity: 0;
  transform: translateY(8px);
}
.ob-slide-leave-to {
  opacity: 0;
  transform: translateY(-8px);
}
</style>
