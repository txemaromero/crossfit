<script setup>
import { computed, useId } from 'vue'

const props = defineProps({
  label: { type: String, required: true },
  error: { type: String, default: '' },
  hint: { type: String, default: '' },
})

const id = useId()
const messageId = `${id}-message`

/** Accessibility attributes for the control: `<input v-bind="attrs">`. */
const attrs = computed(() => ({
  id,
  'aria-invalid': props.error ? 'true' : undefined,
  'aria-describedby': props.error || props.hint ? messageId : undefined,
}))
</script>

<template>
  <div class="field">
    <label class="field-label" :for="id">{{ label }}</label>
    <slot :attrs="attrs" />
    <p v-if="error" :id="messageId" class="field-error">{{ error }}</p>
    <p v-else-if="hint" :id="messageId" class="field-hint">{{ hint }}</p>
  </div>
</template>
