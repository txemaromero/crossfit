<script setup>
import { reactive, ref } from 'vue'
import FormField from '@/components/FormField.vue'
import ResendVerificationButton from '@/components/ResendVerificationButton.vue'
import AuthLayout from '@/layouts/AuthLayout.vue'
import { useAuthStore } from '@/stores/auth'
import { toOptionalNumber, validateRegistration } from '@/utils/validation'

const auth = useAuthStore()

const form = reactive({
  name: '',
  email: '',
  password: '',
  passwordConfirmation: '',
  weight: '',
  height: '',
})
const errors = ref({})
const generalError = ref('')
const submitting = ref(false)
/** E-mail of the account just created: it has to be confirmed before logging in. */
const registeredEmail = ref('')

async function submit() {
  generalError.value = ''
  errors.value = validateRegistration(form)
  if (Object.keys(errors.value).length > 0) return
  submitting.value = true
  try {
    const user = await auth.register({
      name: form.name.trim(),
      email: form.email.trim(),
      password: form.password,
      weight: toOptionalNumber(form.weight),
      height: toOptionalNumber(form.height),
    })
    registeredEmail.value = user.email
  } catch (error) {
    errors.value = error.status === 409 ? { email: error.message } : (error.fieldErrors ?? {})
    if (error.status !== 409) generalError.value = error.message
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <AuthLayout :subtitle="registeredEmail ? 'Confirma tu email' : 'Crea tu cuenta de atleta'">
    <section v-if="registeredEmail" class="stack check-email">
      <p class="alert alert-success" role="status">
        Te hemos enviado un email a <strong>{{ registeredEmail }}</strong> con un enlace para
        confirmar tu cuenta.
      </p>
      <p class="small muted">
        Ábrelo para activar la cuenta y después inicia sesión. Si no lo encuentras, revisa el correo
        no deseado o pide otro.
      </p>
      <ResendVerificationButton :email="registeredEmail" />
      <RouterLink :to="{ name: 'login' }" class="btn btn-primary btn-block"
        >Ir a iniciar sesión</RouterLink
      >
    </section>

    <form v-else class="stack" novalidate @submit.prevent="submit">
      <p v-if="generalError" class="alert alert-error" role="alert">{{ generalError }}</p>

      <FormField v-slot="{ attrs }" label="Nombre" :error="errors.name">
        <input v-model="form.name" v-bind="attrs" class="input" name="name" autocomplete="name" />
      </FormField>

      <FormField v-slot="{ attrs }" label="Email" :error="errors.email">
        <input
          v-model="form.email"
          v-bind="attrs"
          class="input"
          type="email"
          name="email"
          autocomplete="email"
        />
      </FormField>

      <FormField
        v-slot="{ attrs }"
        label="Contraseña"
        :error="errors.password"
        hint="Entre 8 y 72 caracteres"
      >
        <input
          v-model="form.password"
          v-bind="attrs"
          class="input"
          type="password"
          name="password"
          autocomplete="new-password"
        />
      </FormField>

      <FormField
        v-slot="{ attrs }"
        label="Repite la contraseña"
        :error="errors.passwordConfirmation"
      >
        <input
          v-model="form.passwordConfirmation"
          v-bind="attrs"
          class="input"
          type="password"
          name="passwordConfirmation"
          autocomplete="new-password"
        />
      </FormField>

      <div class="form-grid form-grid-2">
        <FormField v-slot="{ attrs }" label="Peso (kg)" :error="errors.weight" hint="Opcional">
          <input
            v-model="form.weight"
            v-bind="attrs"
            class="input"
            inputmode="decimal"
            name="weight"
          />
        </FormField>
        <FormField v-slot="{ attrs }" label="Altura (cm)" :error="errors.height" hint="Opcional">
          <input
            v-model="form.height"
            v-bind="attrs"
            class="input"
            inputmode="decimal"
            name="height"
          />
        </FormField>
      </div>

      <button type="submit" class="btn btn-primary btn-block" :disabled="submitting">
        {{ submitting ? 'Creando cuenta…' : 'Crear cuenta' }}
      </button>

      <p class="small muted login-link">
        ¿Ya tienes cuenta?
        <RouterLink :to="{ name: 'login' }">Inicia sesión</RouterLink>
      </p>
    </form>
  </AuthLayout>
</template>

<style scoped>
.login-link {
  text-align: center;
}
</style>
