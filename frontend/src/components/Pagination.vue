<script setup>
defineProps({
  /** Zero-based page, as in the API. */
  page: { type: Number, required: true },
  totalPages: { type: Number, required: true },
})

defineEmits(['update:page'])
</script>

<template>
  <nav v-if="totalPages > 1" class="pagination" aria-label="Paginación">
    <button
      type="button"
      class="btn btn-secondary btn-sm"
      :disabled="page <= 0"
      @click="$emit('update:page', page - 1)"
    >
      Anterior
    </button>
    <span class="small muted">Página {{ page + 1 }} de {{ totalPages }}</span>
    <button
      type="button"
      class="btn btn-secondary btn-sm"
      :disabled="page >= totalPages - 1"
      @click="$emit('update:page', page + 1)"
    >
      Siguiente
    </button>
  </nav>
</template>

<style scoped>
.pagination {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: var(--space-3);
  margin-top: var(--space-4);
}
</style>
