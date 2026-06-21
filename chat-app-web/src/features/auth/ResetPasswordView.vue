<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import AuthLayout from '@/layouts/AuthLayout.vue'
import AppButton from '@/components/ui/AppButton.vue'
import { authApi } from '@/api/auth.api'
import { useNotificationStore } from '@/stores/notification.store'
import { errorMessage } from '@/api/http'

const route = useRoute()
const router = useRouter()
const notify = useNotificationStore()

const token = computed(() => (route.query.token as string) || '')
const password = ref('')
const loading = ref(false)

const inputClass =
  'w-full rounded-xl border border-border bg-surface px-4 py-3 text-sm text-ink outline-none transition placeholder:text-faint focus:border-accent focus:ring-2 focus:ring-accent/20'

async function submit() {
  loading.value = true
  try {
    await authApi.resetPassword(token.value, password.value)
    notify.success('Password updated — please sign in.')
    router.replace('/login')
  } catch (err) {
    notify.error(errorMessage(err, 'This reset link is invalid or expired.'))
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <AuthLayout>
    <div class="animate-fade-up">
      <h2 class="font-display text-3xl font-bold tracking-tight text-ink">Choose a new password</h2>

      <div v-if="!token" class="mt-6 rounded-xl border border-danger/30 bg-danger/10 p-4 text-sm text-danger">
        This link is missing its token. Request a new reset email.
      </div>

      <form v-else class="mt-8 space-y-4" @submit.prevent="submit">
        <input
          v-model="password"
          type="password"
          :class="inputClass"
          autocomplete="new-password"
          placeholder="New password (8+ characters)"
          required
        />
        <AppButton type="submit" block :loading="loading">Update password</AppButton>
      </form>

      <p class="mt-6 text-center text-sm text-muted">
        <RouterLink to="/login" class="font-semibold text-accent hover:underline">Back to sign in</RouterLink>
      </p>
    </div>
  </AuthLayout>
</template>
