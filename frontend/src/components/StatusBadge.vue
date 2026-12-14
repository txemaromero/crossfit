<script setup>
import { labelOf, PROPOSAL_STATUS_LABELS } from '@/utils/labels'

defineProps({
  status: { type: String, required: true },
})
</script>

<template>
  <span class="badge status-badge" :class="`status-badge--${status.toLowerCase()}`">
    {{ labelOf(PROPOSAL_STATUS_LABELS, status) }}
  </span>
</template>

<style scoped>
.status-badge--pending {
  background: var(--color-warning-bg);
  border-color: var(--color-warning-border);
  color: var(--color-warning);
}

.status-badge--approved {
  background: var(--color-success-bg);
  border-color: var(--color-success-border);
  color: var(--color-success);
}

.status-badge--rejected {
  background: var(--color-danger-bg);
  border-color: var(--color-danger-border);
  color: var(--color-danger);
}
</style>
