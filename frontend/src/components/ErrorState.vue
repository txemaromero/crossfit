<script setup>
defineProps({
  error: { type: [Object, String], required: true },
  title: { type: String, default: 'No se han podido cargar los datos' },
})

defineEmits(['retry'])
</script>

<template>
  <div class="alert alert-error error-state" role="alert">
    <p class="error-state__title">{{ title }}</p>
    <p>{{ typeof error === 'string' ? error : error.message }}</p>
    <button type="button" class="btn btn-secondary btn-sm" @click="$emit('retry')">
      Reintentar
    </button>
  </div>
</template>

<style scoped>
.error-state {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: var(--space-2);
}

.error-state__title {
  font-weight: 600;
}
</style>
