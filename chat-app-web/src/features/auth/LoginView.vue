<script setup lang="ts">
import { ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import AuthLayout from '@/layouts/AuthLayout.vue'
import AppButton from '@/components/ui/AppButton.vue'
import { useAuthStore } from '@/stores/auth.store'
import { useNotificationStore } from '@/stores/notification.store'
import { errorMessage } from '@/api/http'

const auth = useAuthStore()
const notify = useNotificationStore()
const router = useRouter()
const route = useRoute()

const identifier = ref('')
const password = ref('')
const loading = ref(false)

const inputClass =
  'w-full rounded-xl border border-border bg-surface px-4 py-3 text-sm text-ink outline-none transition placeholder:text-faint focus:border-accent focus:ring-2 focus:ring-accent/20'

async function submit() {
  loading.value = true
  try {
    await auth.login(identifier.value.trim(), password.value)
    const redirect = (route.query.redirect as string) || '/'
    router.replace(redirect)
  } catch (err) {
    notify.error(errorMessage(err, 'Could not sign in.'))
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <AuthLayout>
    <div class="animate-fade-up">
      <h2 class="font-display text-3xl font-bold tracking-tight text-ink">Welcome back</h2>
      <p class="mt-2 text-sm text-muted">Sign in to pick up where you left off.</p>

      <form class="mt-8 space-y-4" @submit.prevent="submit">
        <div>
          <label class="mb-1.5 block text-xs font-semibold tracking-wide text-muted uppercase">
            Email or username
          </label>
          <input v-model="identifier" :class="inputClass" autocomplete="username" required />
        </div>
        <div>
          <div class="mb-1.5 flex items-center justify-between">
            <label class="block text-xs font-semibold tracking-wide text-muted uppercase">
              Password
            </label>
            <RouterLink to="/forgot-password" class="text-xs font-semibold text-accent hover:underline">
              Forgot?
            </RouterLink>
          </div>
          <input
            v-model="password"
            type="password"
            :class="inputClass"
            autocomplete="current-password"
            required
          />
        </div>
        <AppButton type="submit" block :loading="loading">Sign in</AppButton>
      </form>

      <p class="mt-6 text-center text-sm text-muted">
        New here?
        <RouterLink to="/register" class="font-semibold text-accent hover:underline">
          Create an account
        </RouterLink>
      </p>
    </div>
  </AuthLayout>
</template>
