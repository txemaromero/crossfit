<script setup>
defineProps({
  title: { type: String, required: true },
  description: { type: String, default: '' },
})
</script>

<template>
  <div class="empty-state card">
    <p class="empty-state__title">{{ title }}</p>
    <p v-if="description" class="muted small">{{ description }}</p>
    <div v-if="$slots.default" class="empty-state__actions">
      <slot />
    </div>
  </div>
</template>

<style scoped>
.empty-state {
  text-align: center;
  padding: var(--space-8) var(--space-5);
}

.empty-state__title {
  font-weight: 600;
  margin-bottom: var(--space-1);
}

.empty-state__actions {
  margin-top: var(--space-4);
  display: flex;
  justify-content: center;
  gap: var(--space-3);
  flex-wrap: wrap;
}
</style>
