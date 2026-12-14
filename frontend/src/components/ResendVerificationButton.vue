<script setup>
import { onBeforeUnmount, ref } from 'vue'
import { resendVerification } from '@/api/auth'
import { useUiStore } from '@/stores/ui'

/**
 * Asks for a new e-mail verification link for `email`. The API answers the same whether the account exists or not,
 * so the message does not tell either. After a request the button waits COOLDOWN_SECONDS before the next one.
 */
const props = defineProps({
  email: { type: String, default: '' },
  label: { type: String, default: 'Reenviar el email de confirmación' },
})

const COOLDOWN_SECONDS = 30
const ui = useUiStore()
const sending = ref(false)
const waiting = ref(0)
let timer = null

function startCooldown() {
  waiting.value = COOLDOWN_SECONDS
  timer = setInterval(() => {
    waiting.value -= 1
    if (waiting.value <= 0) clearInterval(timer)
  }, 1000)
}

async function resend() {
  if (!props.email || sending.value || waiting.value > 0) return
  sending.value = true
  try {
    await resendVerification(props.email)
    ui.success('Si la cuenta está pendiente de confirmar, te hemos enviado un enlace nuevo')
    startCooldown()
  } catch (error) {
    ui.error(error.message)
  } finally {
    sending.value = false
  }
}

onBeforeUnmount(() => clearInterval(timer))
</script>

<template>
  <button
    type="button"
    class="btn btn-secondary btn-block"
    :disabled="!email || sending || waiting > 0"
    @click="resend"
  >
    {{ sending ? 'Enviando…' : waiting > 0 ? `Podrás pedir otro en ${waiting} s` : label }}
  </button>
</template>
