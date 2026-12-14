<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { verifyEmail } from '@/api/auth'
import FormField from '@/components/FormField.vue'
import LoadingState from '@/components/LoadingState.vue'
import ResendVerificationButton from '@/components/ResendVerificationButton.vue'
import AuthLayout from '@/layouts/AuthLayout.vue'
import { validateEmail } from '@/utils/validation'

/**
 * Page of the link of the verification e-mail (/verify-email?token=...): sends the token to the API and tells
 * whether the account is now active. An unknown, used or expired link offers to send a new one.
 */
const route = useRoute()

/** 'verifying' | 'verified' | 'invalid' (bad link) | 'failed' (no answer from the server) */
const state = ref('verifying')
const message = ref('')
const email = ref('')
const emailError = ref('')

const token = computed(() =>
  typeof route.query.token === 'string' ? route.query.token.trim() : '',
)
const subtitle = computed(
  () =>
    ({
      verifying: 'Confirmando tu email…',
      verified: 'Email confirmado',
      invalid: 'Enlace no válido',
      failed: 'No se ha podido confirmar',
    })[state.value],
)
/** Message of the e-mail field, or '' when it is valid. */
function emailProblem(value) {
  const errors = {}
  validateEmail(value, errors)
  return errors.email ?? ''
}
const validEmail = computed(() => (emailProblem(email.value) ? '' : email.value.trim()))

async function verify() {
  if (!token.value) {
    state.value = 'invalid'
    message.value = 'El enlace no está completo. Ábrelo de nuevo desde el email o pide uno nuevo.'
    return
  }
  state.value = 'verifying'
  try {
    await verifyEmail(token.value)
    state.value = 'verified'
  } catch (error) {
    state.value = error.status === 400 ? 'invalid' : 'failed'
    message.value = error.message
  }
}

function checkEmail() {
  emailError.value = emailProblem(email.value)
}

onMounted(verify)
</script>

<template>
  <AuthLayout :subtitle="subtitle">
    <LoadingState v-if="state === 'verifying'" label="Confirmando tu email…" />

    <section v-else-if="state === 'verified'" class="stack">
      <p class="alert alert-success" role="status">
        Tu email está confirmado y la cuenta ya está activa. Ya puedes iniciar sesión.
      </p>
      <RouterLink :to="{ name: 'login' }" class="btn btn-primary btn-block"
        >Iniciar sesión</RouterLink
      >
    </section>

    <section v-else-if="state === 'failed'" class="stack">
      <p class="alert alert-error" role="alert">{{ message }}</p>
      <button type="button" class="btn btn-primary btn-block" @click="verify">
        Volver a intentarlo
      </button>
    </section>

    <section v-else class="stack">
      <p class="alert alert-error" role="alert">{{ message }}</p>
      <p class="small muted">
        Si ya confirmaste tu email, inicia sesión. Si no, escribe tu email y te enviaremos un enlace
        nuevo.
      </p>
      <FormField v-slot="{ attrs }" label="Email" :error="emailError">
        <input
          v-model="email"
          v-bind="attrs"
          class="input"
          type="email"
          name="email"
          autocomplete="email"
          @blur="checkEmail"
        />
      </FormField>
      <ResendVerificationButton :email="validEmail" label="Enviar un enlace nuevo" />
      <RouterLink :to="{ name: 'login' }" class="btn btn-primary btn-block"
        >Ir a iniciar sesión</RouterLink
      >
    </section>
  </AuthLayout>
</template>
