<script setup>
import ModalDialog from './ModalDialog.vue'

defineProps({
  open: { type: Boolean, required: true },
  title: { type: String, default: '¿Seguro?' },
  message: { type: String, required: true },
  confirmLabel: { type: String, default: 'Eliminar' },
  /** Red confirm button for destructive actions. */
  danger: { type: Boolean, default: true },
  busy: { type: Boolean, default: false },
})

defineEmits(['confirm', 'cancel'])
</script>

<template>
  <ModalDialog :open="open" :title="title" :busy="busy" @close="$emit('cancel')">
    <p>{{ message }}</p>
    <template #footer>
      <button type="button" class="btn btn-secondary" :disabled="busy" @click="$emit('cancel')">
        Cancelar
      </button>
      <button
        type="button"
        class="btn"
        :class="danger ? 'btn-danger' : 'btn-primary'"
        :disabled="busy"
        @click="$emit('confirm')"
      >
        {{ busy ? 'Procesando…' : confirmLabel }}
      </button>
    </template>
  </ModalDialog>
</template>
