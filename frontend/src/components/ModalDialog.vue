<script setup>
import { nextTick, onBeforeUnmount, ref, useId, watch } from 'vue'

const props = defineProps({
  open: { type: Boolean, required: true },
  title: { type: String, required: true },
  /** Prevents closing while an operation is in progress. */
  busy: { type: Boolean, default: false },
})

const emit = defineEmits(['close'])

const titleId = useId()
const panel = ref(null)
let previousFocus = null

function close() {
  if (!props.busy) emit('close')
}

function onKeydown(event) {
  if (event.key === 'Escape') close()
}

watch(
  () => props.open,
  async (open) => {
    if (open) {
      previousFocus = document.activeElement
      document.addEventListener('keydown', onKeydown)
      await nextTick()
      const focusable = panel.value?.querySelector(
        'input, select, textarea, button:not(.modal__close)',
      )
      ;(focusable ?? panel.value)?.focus()
    } else {
      document.removeEventListener('keydown', onKeydown)
      previousFocus?.focus?.()
    }
  },
  { immediate: true },
)

onBeforeUnmount(() => document.removeEventListener('keydown', onKeydown))
</script>

<template>
  <div v-if="open" class="modal" @mousedown.self="close">
    <div
      ref="panel"
      class="modal__panel"
      role="dialog"
      aria-modal="true"
      :aria-labelledby="titleId"
      tabindex="-1"
    >
      <header class="modal__header">
        <h2 :id="titleId" class="modal__title">{{ title }}</h2>
        <button
          type="button"
          class="btn btn-ghost btn-sm modal__close"
          aria-label="Cerrar"
          :disabled="busy"
          @click="close"
        >
          ✕
        </button>
      </header>
      <div class="modal__body">
        <slot />
      </div>
      <footer v-if="$slots.footer" class="modal__footer">
        <slot name="footer" />
      </footer>
    </div>
  </div>
</template>

<style scoped>
.modal {
  position: fixed;
  inset: 0;
  z-index: 50;
  display: flex;
  align-items: flex-end;
  justify-content: center;
  background: rgb(17 24 39 / 0.45);
  padding: 0;
}

.modal__panel {
  width: 100%;
  max-height: 92vh;
  overflow-y: auto;
  background: var(--color-surface);
  border-radius: var(--radius-lg) var(--radius-lg) 0 0;
  box-shadow: var(--shadow-lg);
}

.modal__panel:focus {
  outline: none;
}

.modal__header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-3);
  padding: var(--space-4) var(--space-5);
  border-bottom: 1px solid var(--color-border);
}

.modal__title {
  font-size: var(--text-lg);
}

.modal__body {
  padding: var(--space-5);
}

.modal__footer {
  display: flex;
  flex-wrap: wrap;
  justify-content: flex-end;
  gap: var(--space-3);
  padding: var(--space-4) var(--space-5);
  border-top: 1px solid var(--color-border);
}

@media (min-width: 640px) {
  .modal {
    align-items: center;
    padding: var(--space-4);
  }

  .modal__panel {
    max-width: 560px;
    border-radius: var(--radius-lg);
  }
}
</style>
