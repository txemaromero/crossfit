<script setup>
import { computed, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import FormField from '@/components/FormField.vue'
import ResendVerificationButton from '@/components/ResendVerificationButton.vue'
import AuthLayout from '@/layouts/AuthLayout.vue'
import { safeRedirect } from '@/router/guards'
import { useAuthStore } from '@/stores/auth'
import { validateLogin } from '@/utils/validation'

const auth = useAuthStore()
const route = useRoute()
const router = useRouter()

const form = reactive({ email: '', password: '' })
const errors = ref({})
const generalError = ref('')
const submitting = ref(false)
/** The password was right but the e-mail is not confirmed yet: offer a new link. */
const unverified = ref(false)

const notice = computed(() =>
  auth.endReason === 'expired' ? 'Tu sesión ha caducado. Vuelve a iniciar sesión.' : '',
)

async function submit() {
  generalError.value = ''
  unverified.value = false
  errors.value = validateLogin(form)
  if (Object.keys(errors.value).length > 0) return
  submitting.value = true
  try {
    await auth.login(form.email.trim(), form.password)
    await router.replace(safeRedirect(route.query.redirect))
  } catch (error) {
    errors.value = error.fieldErrors ?? {}
    generalError.value = error.message
    unverified.value = error.code === 'EMAIL_NOT_VERIFIED'
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <AuthLayout>
    <form class="stack" novalidate @submit.prevent="submit">
      <p v-if="notice && !generalError" class="alert alert-info">{{ notice }}</p>
      <div v-if="unverified" class="alert alert-warning stack-sm" role="alert">
        <p>{{ generalError }}</p>
        <ResendVerificationButton :email="form.email.trim()" />
      </div>
      <p v-else-if="generalError" class="alert alert-error" role="alert">{{ generalError }}</p>

      <FormField v-slot="{ attrs }" label="Email" :error="errors.email">
        <input
          v-model="form.email"
          v-bind="attrs"
          class="input"
          type="email"
          name="email"
          autocomplete="email"
          placeholder="tu@email.com"
        />
      </FormField>

      <FormField v-slot="{ attrs }" label="Contraseña" :error="errors.password">
        <input
          v-model="form.password"
          v-bind="attrs"
          class="input"
          type="password"
          name="password"
          autocomplete="current-password"
        />
      </FormField>

      <button type="submit" class="btn btn-primary btn-block" :disabled="submitting">
        {{ submitting ? 'Iniciando sesión…' : 'Iniciar sesión' }}
      </button>

      <p class="small muted register-link">
        ¿No tienes cuenta?
        <RouterLink :to="{ name: 'register' }">Regístrate aquí</RouterLink>
      </p>
    </form>
  </AuthLayout>
</template>

<style scoped>
.register-link {
  text-align: center;
}
</style>
