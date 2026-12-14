<script setup>
import { useUiStore } from '@/stores/ui'

const ui = useUiStore()
</script>

<template>
  <div class="toasts" role="status" aria-live="polite">
    <div
      v-for="toast in ui.toasts"
      :key="toast.id"
      class="toast"
      :class="`toast--${toast.type}`"
      :role="toast.type === 'error' ? 'alert' : undefined"
    >
      <span>
        <span v-if="toast.type === 'record'" class="toast__icon" aria-hidden="true">🏆</span>
        {{ toast.message }}
      </span>
      <button
        type="button"
        class="toast__close"
        aria-label="Cerrar aviso"
        @click="ui.dismiss(toast.id)"
      >
        ✕
      </button>
    </div>
  </div>
</template>

<style scoped>
.toasts {
  position: fixed;
  right: var(--space-4);
  bottom: var(--space-4);
  left: var(--space-4);
  z-index: 60;
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  pointer-events: none;
}

.toast {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: var(--space-3);
  padding: var(--space-3) var(--space-4);
  border-radius: var(--radius);
  background: var(--color-primary);
  color: var(--color-on-primary);
  box-shadow: var(--shadow-lg);
  font-size: var(--text-sm);
  pointer-events: auto;
}

.toast--success {
  background: var(--color-success);
}

.toast--error {
  background: var(--color-danger);
}

.toast--record {
  background: var(--color-warning);
  font-weight: 600;
}

.toast__icon {
  margin-right: var(--space-1);
}

.toast__close {
  background: none;
  border: none;
  color: inherit;
  cursor: pointer;
  opacity: 0.8;
  padding: 0;
}

@media (min-width: 640px) {
  .toasts {
    left: auto;
    width: 380px;
  }
}
</style>
