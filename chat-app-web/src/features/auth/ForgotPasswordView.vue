<script setup lang="ts">
import { ref } from 'vue'
import AuthLayout from '@/layouts/AuthLayout.vue'
import AppButton from '@/components/ui/AppButton.vue'
import { authApi } from '@/api/auth.api'

const email = ref('')
const loading = ref(false)
const sent = ref(false)

const inputClass =
  'w-full rounded-xl border border-border bg-surface px-4 py-3 text-sm text-ink outline-none transition placeholder:text-faint focus:border-accent focus:ring-2 focus:ring-accent/20'

async function submit() {
  loading.value = true
  try {
    await authApi.forgotPassword(email.value.trim())
  } finally {
    // Always show the same message (no account enumeration).
    sent.value = true
    loading.value = false
  }
}
</script>

<template>
  <AuthLayout>
    <div class="animate-fade-up">
      <h2 class="font-display text-3xl font-bold tracking-tight text-ink">Reset your password</h2>

      <div v-if="sent" class="mt-6 rounded-xl border border-border bg-surface-2 p-4 text-sm text-muted">
        If an account exists for <span class="font-semibold text-ink">{{ email }}</span>, a reset
        link is on its way. Check your inbox.
      </div>

      <form v-else class="mt-8 space-y-4" @submit.prevent="submit">
        <p class="text-sm text-muted">Enter your email and we'll send a reset link.</p>
        <input v-model="email" type="email" :class="inputClass" placeholder="you@example.com" required />
        <AppButton type="submit" block :loading="loading">Send reset link</AppButton>
      </form>

      <p class="mt-6 text-center text-sm text-muted">
        <RouterLink to="/login" class="font-semibold text-accent hover:underline">Back to sign in</RouterLink>
      </p>
    </div>
  </AuthLayout>
</template>
