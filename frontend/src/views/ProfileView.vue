<script setup>
import { onMounted, reactive, ref } from 'vue'
import * as usersApi from '@/api/users'
import ErrorState from '@/components/ErrorState.vue'
import FormField from '@/components/FormField.vue'
import LoadingState from '@/components/LoadingState.vue'
import { useAsync } from '@/composables/useAsync'
import { useAuthStore } from '@/stores/auth'
import { useUiStore } from '@/stores/ui'
import { labelOf, ROLE_LABELS } from '@/utils/labels'
import { toOptionalNumber, validatePasswordChange, validateProfile } from '@/utils/validation'

const auth = useAuthStore()
const ui = useUiStore()

const { data: profile, loading, error, run } = useAsync(usersApi.getProfile)

const editing = ref(false)
const profileForm = reactive({ name: '', weight: '', height: '' })
const profileErrors = ref({})
const savingProfile = ref(false)

function fillProfileForm() {
  profileForm.name = profile.value?.name ?? ''
  profileForm.weight = profile.value?.weight != null ? String(profile.value.weight) : ''
  profileForm.height = profile.value?.height != null ? String(profile.value.height) : ''
}

onMounted(async () => {
  await run()
  fillProfileForm()
})

function startEditing() {
  fillProfileForm()
  profileErrors.value = {}
  editing.value = true
}

function cancelEditing() {
  fillProfileForm()
  profileErrors.value = {}
  editing.value = false
}

async function saveProfile() {
  profileErrors.value = validateProfile(profileForm)
  if (Object.keys(profileErrors.value).length > 0) return
  savingProfile.value = true
  try {
    profile.value = await usersApi.updateProfile({
      name: profileForm.name.trim(),
      weight: toOptionalNumber(profileForm.weight),
      height: toOptionalNumber(profileForm.height),
    })
    auth.setUser(profile.value)
    fillProfileForm()
    editing.value = false
    ui.success('Perfil actualizado')
  } catch (e) {
    profileErrors.value = e.fieldErrors ?? {}
    ui.error(e.message)
  } finally {
    savingProfile.value = false
  }
}

const emptyPasswordForm = () => ({
  currentPassword: '',
  newPassword: '',
  newPasswordConfirmation: '',
})
const passwordForm = reactive(emptyPasswordForm())
const passwordErrors = ref({})
const savingPassword = ref(false)

async function changePassword() {
  passwordErrors.value = validatePasswordChange(passwordForm)
  if (Object.keys(passwordErrors.value).length > 0) return
  savingPassword.value = true
  try {
    await usersApi.changePassword({
      currentPassword: passwordForm.currentPassword,
      newPassword: passwordForm.newPassword,
    })
    Object.assign(passwordForm, emptyPasswordForm())
    ui.success('Contraseña cambiada')
  } catch (e) {
    passwordErrors.value = e.fieldErrors ?? {}
    if (Object.keys(passwordErrors.value).length === 0) ui.error(e.message)
  } finally {
    savingPassword.value = false
  }
}
</script>

<template>
  <section>
    <header class="page-header">
      <div>
        <h1>Perfil</h1>
        <p>Tus datos y tu contraseña</p>
      </div>
    </header>

    <LoadingState v-if="loading && !profile" />
    <ErrorState v-else-if="error" :error="error" @retry="run" />
    <div v-else-if="profile" class="grid grid-2">
      <article class="card">
        <h2 class="card-title">Información personal</h2>
        <p class="card-subtitle">{{ labelOf(ROLE_LABELS, profile.role) }}</p>
        <form class="stack" novalidate @submit.prevent="saveProfile">
          <FormField v-slot="{ attrs }" label="Email" hint="El email no se puede modificar">
            <input :value="profile.email" v-bind="attrs" class="input" type="email" readonly />
          </FormField>
          <FormField v-slot="{ attrs }" label="Nombre" :error="profileErrors.name">
            <input
              v-model="profileForm.name"
              v-bind="attrs"
              class="input"
              name="name"
              :disabled="!editing"
            />
          </FormField>
          <div class="form-grid form-grid-2">
            <FormField v-slot="{ attrs }" label="Peso (kg)" :error="profileErrors.weight">
              <input
                v-model="profileForm.weight"
                v-bind="attrs"
                class="input"
                inputmode="decimal"
                name="weight"
                :disabled="!editing"
              />
            </FormField>
            <FormField v-slot="{ attrs }" label="Altura (cm)" :error="profileErrors.height">
              <input
                v-model="profileForm.height"
                v-bind="attrs"
                class="input"
                inputmode="decimal"
                name="height"
                :disabled="!editing"
              />
            </FormField>
          </div>
          <div class="form-actions">
            <button v-if="!editing" type="button" class="btn btn-primary" @click="startEditing">
              Editar perfil
            </button>
            <template v-else>
              <button
                type="button"
                class="btn btn-secondary"
                :disabled="savingProfile"
                @click="cancelEditing"
              >
                Cancelar
              </button>
              <button type="submit" class="btn btn-primary" :disabled="savingProfile">
                {{ savingProfile ? 'Guardando…' : 'Guardar cambios' }}
              </button>
            </template>
          </div>
        </form>
      </article>

      <article class="card">
        <h2 class="card-title">Cambiar contraseña</h2>
        <p class="card-subtitle">Entre 8 y 72 caracteres</p>
        <form class="stack" novalidate @submit.prevent="changePassword">
          <FormField
            v-slot="{ attrs }"
            label="Contraseña actual"
            :error="passwordErrors.currentPassword"
          >
            <input
              v-model="passwordForm.currentPassword"
              v-bind="attrs"
              class="input"
              type="password"
              autocomplete="current-password"
            />
          </FormField>
          <FormField
            v-slot="{ attrs }"
            label="Nueva contraseña"
            :error="passwordErrors.newPassword"
          >
            <input
              v-model="passwordForm.newPassword"
              v-bind="attrs"
              class="input"
              type="password"
              autocomplete="new-password"
            />
          </FormField>
          <FormField
            v-slot="{ attrs }"
            label="Repite la nueva contraseña"
            :error="passwordErrors.newPasswordConfirmation"
          >
            <input
              v-model="passwordForm.newPasswordConfirmation"
              v-bind="attrs"
              class="input"
              type="password"
              autocomplete="new-password"
            />
          </FormField>
          <div class="form-actions">
            <button type="submit" class="btn btn-primary" :disabled="savingPassword">
              {{ savingPassword ? 'Guardando…' : 'Cambiar contraseña' }}
            </button>
          </div>
        </form>
      </article>
    </div>
  </section>
</template>
