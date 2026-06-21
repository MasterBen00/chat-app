<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import AuthLayout from '@/layouts/AuthLayout.vue'
import AppButton from '@/components/ui/AppButton.vue'
import { authApi } from '@/api/auth.api'

const route = useRoute()
const state = ref<'verifying' | 'ok' | 'fail'>('verifying')

onMounted(async () => {
  const token = (route.query.token as string) || ''
  if (!token) {
    state.value = 'fail'
    return
  }
  try {
    await authApi.verifyEmail(token)
    state.value = 'ok'
  } catch {
    state.value = 'fail'
  }
})
</script>

<template>
  <AuthLayout>
    <div class="animate-fade-up text-center">
      <p v-if="state === 'verifying'" class="text-muted">Verifying your email…</p>

      <template v-else-if="state === 'ok'">
        <div class="mx-auto grid size-14 place-items-center rounded-2xl bg-online/15 text-online">
          <svg viewBox="0 0 24 24" class="size-7" fill="none" stroke="currentColor" stroke-width="2.5">
            <path d="m5 12 5 5L20 7" stroke-linecap="round" stroke-linejoin="round" />
          </svg>
        </div>
        <h2 class="mt-4 font-display text-2xl font-bold text-ink">Email verified</h2>
        <p class="mt-1 text-sm text-muted">Your account is all set.</p>
      </template>

      <template v-else>
        <h2 class="font-display text-2xl font-bold text-ink">Verification failed</h2>
        <p class="mt-1 text-sm text-muted">This link is invalid or has expired.</p>
      </template>

      <RouterLink to="/" class="mt-6 inline-block">
        <AppButton>Go to Ember</AppButton>
      </RouterLink>
    </div>
  </AuthLayout>
</template>
