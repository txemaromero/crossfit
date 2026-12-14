<script setup>
import { computed } from 'vue'
import TypeBadge from './TypeBadge.vue'
import { formatLongDate, todayIso } from '@/utils/dates'

const props = defineProps({
  /** WodResponse: {id, name, description, type, date, approved, myResult} */
  wod: { type: Object, required: true },
  showDate: { type: Boolean, default: false },
  /** Hides the action button (e.g. on the result page itself). */
  hideAction: { type: Boolean, default: false },
  today: { type: String, default: () => todayIso() },
})

const isFuture = computed(() => props.wod.date > props.today)
</script>

<template>
  <article class="card wod-card" :aria-labelledby="`wod-${wod.id}-title`">
    <header class="wod-card__header">
      <div>
        <h2 :id="`wod-${wod.id}-title`" class="wod-card__title">{{ wod.name }}</h2>
        <p v-if="showDate" class="muted small">{{ formatLongDate(wod.date) }}</p>
      </div>
      <div class="row">
        <span v-if="!wod.approved" class="badge">Borrador</span>
        <TypeBadge :type="wod.type" />
      </div>
    </header>

    <p class="pre-line wod-card__description">{{ wod.description }}</p>

    <footer v-if="!hideAction" class="wod-card__footer">
      <p v-if="wod.myResult" class="wod-card__result">
        Tu resultado: <strong class="mono">{{ wod.myResult.result }}</strong>
      </p>
      <span v-if="isFuture" class="muted small">Podrás registrar tu resultado el día del WOD</span>
      <RouterLink
        v-else
        :to="{ name: 'wod-result', params: { id: wod.id } }"
        class="btn"
        :class="wod.myResult ? 'btn-secondary' : 'btn-primary'"
      >
        {{ wod.myResult ? 'Ver mi resultado' : 'Añadir resultado' }}
      </RouterLink>
    </footer>
  </article>
</template>

<style scoped>
.wod-card {
  display: flex;
  flex-direction: column;
  gap: var(--space-4);
}

.wod-card__header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: var(--space-3);
}

.wod-card__title {
  font-size: var(--text-xl);
}

.wod-card__description {
  color: var(--color-text);
  background: var(--color-surface-muted);
  border-radius: var(--radius);
  padding: var(--space-4);
  font-size: var(--text-sm);
}

.wod-card__footer {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-3);
}

.wod-card__result {
  font-size: var(--text-sm);
}
</style>
