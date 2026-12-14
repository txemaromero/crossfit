<script setup>
import { computed } from 'vue'
import { labelOf, WOD_TYPE_LABELS } from '@/utils/labels'

const props = defineProps({
  type: { type: String, required: true },
})

const modifier = computed(() => props.type.toLowerCase().replace('_', '-'))
</script>

<template>
  <span class="badge type-badge" :class="`type-badge--${modifier}`">
    {{ labelOf(WOD_TYPE_LABELS, type) }}
  </span>
</template>

<style scoped>
.type-badge {
  border-color: transparent;
}

.type-badge--for-time {
  background: var(--badge-for-time-bg);
  color: var(--badge-for-time-text);
}

.type-badge--amrap {
  background: var(--badge-amrap-bg);
  color: var(--badge-amrap-text);
}

.type-badge--emom {
  background: var(--badge-emom-bg);
  color: var(--badge-emom-text);
}
</style>
