<script setup lang="ts">
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import AuthLayout from '@/layouts/AuthLayout.vue'
import AppButton from '@/components/ui/AppButton.vue'
import { useAuthStore } from '@/stores/auth.store'
import { useNotificationStore } from '@/stores/notification.store'
import { errorMessage } from '@/api/http'

const auth = useAuthStore()
const notify = useNotificationStore()
const router = useRouter()

const email = ref('')
const username = ref('')
const displayName = ref('')
const password = ref('')
const loading = ref(false)

const inputClass =
  'w-full rounded-xl border border-border bg-surface px-4 py-3 text-sm text-ink outline-none transition placeholder:text-faint focus:border-accent focus:ring-2 focus:ring-accent/20'

async function submit() {
  loading.value = true
  try {
    await auth.register({
      email: email.value.trim(),
      username: username.value.trim().toLowerCase(),
      displayName: displayName.value.trim(),
      password: password.value,
    })
    router.replace('/')
  } catch (err) {
    notify.error(errorMessage(err, 'Could not create account.'))
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <AuthLayout>
    <div class="animate-fade-up">
      <h2 class="font-display text-3xl font-bold tracking-tight text-ink">Create your account</h2>
      <p class="mt-2 text-sm text-muted">Join the conversation in a minute.</p>

      <form class="mt-8 space-y-4" @submit.prevent="submit">
        <div>
          <label class="mb-1.5 block text-xs font-semibold tracking-wide text-muted uppercase">
            Display name
          </label>
          <input v-model="displayName" :class="inputClass" placeholder="Alice Wonder" required />
        </div>
        <div class="grid grid-cols-2 gap-3">
          <div>
            <label class="mb-1.5 block text-xs font-semibold tracking-wide text-muted uppercase">
              Username
            </label>
            <input v-model="username" :class="inputClass" placeholder="alice" required />
          </div>
          <div>
            <label class="mb-1.5 block text-xs font-semibold tracking-wide text-muted uppercase">
              Email
            </label>
            <input v-model="email" type="email" :class="inputClass" placeholder="a@b.com" required />
          </div>
        </div>
        <div>
          <label class="mb-1.5 block text-xs font-semibold tracking-wide text-muted uppercase">
            Password
          </label>
          <input
            v-model="password"
            type="password"
            :class="inputClass"
            autocomplete="new-password"
            placeholder="At least 8 characters"
            required
          />
        </div>
        <AppButton type="submit" block :loading="loading">Create account</AppButton>
      </form>

      <p class="mt-6 text-center text-sm text-muted">
        Already have an account?
        <RouterLink to="/login" class="font-semibold text-accent hover:underline">Sign in</RouterLink>
      </p>
    </div>
  </AuthLayout>
</template>
