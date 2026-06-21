<script setup lang="ts">
import { ref } from 'vue'
import AppModal from '@/components/ui/AppModal.vue'
import AppButton from '@/components/ui/AppButton.vue'
import AppAvatar from '@/components/ui/AppAvatar.vue'
import { userApi } from '@/api/user.api'
import { errorMessage } from '@/api/http'
import { useAuthStore } from '@/stores/auth.store'
import { useNotificationStore } from '@/stores/notification.store'

const emit = defineEmits<{ close: [] }>()
const auth = useAuthStore()
const notify = useNotificationStore()

const displayName = ref(auth.user?.displayName ?? '')
const username = ref(auth.user?.username ?? '')
const saving = ref(false)
const uploading = ref(false)
const fileInput = ref<HTMLInputElement>()

const showPasswordForm = ref(false)
const currentPassword = ref('')
const newPassword = ref('')
const changingPassword = ref(false)

async function changePassword() {
  changingPassword.value = true
  try {
    await userApi.changePassword(currentPassword.value, newPassword.value)
    notify.success('Password changed.')
    currentPassword.value = ''
    newPassword.value = ''
    showPasswordForm.value = false
  } catch (err) {
    notify.error(errorMessage(err))
  } finally {
    changingPassword.value = false
  }
}

const inputClass =
  'w-full rounded-xl border border-border bg-surface-2 px-4 py-2.5 text-sm text-ink outline-none transition focus:border-accent focus:ring-2 focus:ring-accent/20'

async function save() {
  saving.value = true
  try {
    const updated = await userApi.updateProfile({
      displayName: displayName.value.trim(),
      username: username.value.trim().toLowerCase(),
    })
    auth.user = updated
    notify.success('Profile updated.')
    emit('close')
  } catch (err) {
    notify.error(errorMessage(err))
  } finally {
    saving.value = false
  }
}

async function onFile(e: Event) {
  const file = (e.target as HTMLInputElement).files?.[0]
  if (!file) return
  uploading.value = true
  try {
    auth.user = await userApi.uploadAvatar(file)
    notify.success('Avatar updated.')
  } catch (err) {
    notify.error(errorMessage(err))
  } finally {
    uploading.value = false
  }
}
</script>

<template>
  <AppModal title="Your profile" @close="emit('close')">
    <div class="flex flex-col items-center gap-3">
      <div class="relative">
        <AppAvatar
          :src="auth.user?.profilePicture"
          :name="auth.user?.displayName"
          :user-id="auth.user?.id"
          :size="88"
        />
        <button
          class="absolute right-0 bottom-0 grid size-8 place-items-center rounded-full bg-accent text-accent-contrast shadow-lg ring-2 ring-surface transition hover:bg-accent-strong"
          :disabled="uploading"
          @click="fileInput?.click()"
          aria-label="Change avatar"
        >
          <svg viewBox="0 0 24 24" class="size-4" fill="none" stroke="currentColor" stroke-width="2">
            <path d="M4 7h3l2-2h6l2 2h3v12H4z" stroke-linejoin="round" />
            <circle cx="12" cy="13" r="3.5" />
          </svg>
        </button>
        <input ref="fileInput" type="file" accept="image/*" class="hidden" @change="onFile" />
      </div>
      <p class="text-sm text-muted">@{{ auth.user?.username }}</p>
    </div>

    <div class="mt-6 space-y-4">
      <div>
        <label class="mb-1.5 block text-xs font-semibold tracking-wide text-muted uppercase">
          Display name
        </label>
        <input v-model="displayName" :class="inputClass" />
      </div>
      <div>
        <label class="mb-1.5 block text-xs font-semibold tracking-wide text-muted uppercase">
          Username
        </label>
        <input v-model="username" :class="inputClass" />
      </div>

      <!-- Change password -->
      <div class="border-t border-border pt-4">
        <button
          v-if="!showPasswordForm"
          class="text-sm font-semibold text-accent hover:underline"
          @click="showPasswordForm = true"
        >
          Change password
        </button>
        <div v-else class="space-y-3">
          <input
            v-model="currentPassword"
            type="password"
            :class="inputClass"
            autocomplete="current-password"
            placeholder="Current password"
          />
          <input
            v-model="newPassword"
            type="password"
            :class="inputClass"
            autocomplete="new-password"
            placeholder="New password (8+ chars)"
          />
          <div class="flex justify-end gap-2">
            <AppButton variant="subtle" @click="showPasswordForm = false">Cancel</AppButton>
            <AppButton
              :loading="changingPassword"
              :disabled="!currentPassword || newPassword.length < 8"
              @click="changePassword"
            >
              Update password
            </AppButton>
          </div>
        </div>
      </div>
    </div>

    <template #footer>
      <div class="flex items-center justify-between gap-3">
        <AppButton variant="danger" @click="auth.logout()">Sign out</AppButton>
        <AppButton :loading="saving" @click="save">Save changes</AppButton>
      </div>
    </template>
  </AppModal>
</template>
