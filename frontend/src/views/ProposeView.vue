<script setup>
import { onMounted, reactive, ref } from 'vue'
import EmptyState from '@/components/EmptyState.vue'
import ErrorState from '@/components/ErrorState.vue'
import FormField from '@/components/FormField.vue'
import LoadingState from '@/components/LoadingState.vue'
import StatusBadge from '@/components/StatusBadge.vue'
import TypeBadge from '@/components/TypeBadge.vue'
import { useProposalsStore } from '@/stores/proposals'
import { useUiStore } from '@/stores/ui'
import { formatDateTime } from '@/utils/dates'
import { optionsOf, WOD_TYPE_LABELS } from '@/utils/labels'
import { validateWorkout } from '@/utils/validation'

const proposals = useProposalsStore()
const ui = useUiStore()

const emptyForm = () => ({ name: '', type: 'FOR_TIME', description: '' })
const form = reactive(emptyForm())
const errors = ref({})
const submitting = ref(false)

onMounted(proposals.fetchMine)

async function submit() {
  errors.value = validateWorkout(form)
  if (Object.keys(errors.value).length > 0) return
  submitting.value = true
  try {
    await proposals.submit({
      name: form.name.trim(),
      type: form.type,
      description: form.description.trim(),
    })
    ui.success('Propuesta enviada. El administrador la revisará pronto')
    Object.assign(form, emptyForm())
  } catch (e) {
    errors.value = e.fieldErrors ?? {}
    ui.error(e.message)
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <section>
    <header class="page-header">
      <div>
        <h1>Proponer WOD</h1>
        <p>¿Tienes una idea para el box? Compártela</p>
      </div>
    </header>

    <article class="card">
      <h2 class="card-title">Nueva propuesta</h2>
      <p class="card-subtitle">Sugiere un WOD para que el administrador lo revise</p>
      <form class="stack" novalidate @submit.prevent="submit">
        <div class="form-grid form-grid-2">
          <FormField v-slot="{ attrs }" label="Nombre" :error="errors.name">
            <input
              v-model="form.name"
              v-bind="attrs"
              class="input"
              name="name"
              placeholder="Ej: Murph, Fran, etc."
            />
          </FormField>
          <FormField v-slot="{ attrs }" label="Tipo" :error="errors.type">
            <select v-model="form.type" v-bind="attrs" class="input" name="type">
              <option
                v-for="option in optionsOf(WOD_TYPE_LABELS)"
                :key="option.value"
                :value="option.value"
              >
                {{ option.label }}
              </option>
            </select>
          </FormField>
        </div>
        <FormField v-slot="{ attrs }" label="Descripción" :error="errors.description">
          <textarea
            v-model="form.description"
            v-bind="attrs"
            class="input"
            name="description"
            placeholder="Ejercicios, repeticiones, cargas y tiempo"
          ></textarea>
        </FormField>
        <div class="form-actions">
          <button type="submit" class="btn btn-primary" :disabled="submitting">
            {{ submitting ? 'Enviando…' : 'Enviar propuesta' }}
          </button>
        </div>
      </form>
    </article>

    <h2 class="proposals-title">Mis propuestas</h2>
    <LoadingState v-if="proposals.loading && proposals.mine.length === 0" />
    <ErrorState v-else-if="proposals.error" :error="proposals.error" @retry="proposals.fetchMine" />
    <EmptyState
      v-else-if="proposals.mine.length === 0"
      title="Aún no has propuesto ningún WOD"
      description="Tus propuestas y su estado aparecerán aquí."
    />
    <ul v-else class="stack proposal-list">
      <li v-for="proposal in proposals.mine" :key="proposal.id" class="card stack-sm">
        <div class="row-between">
          <div class="row">
            <strong>{{ proposal.name }}</strong>
            <TypeBadge :type="proposal.type" />
          </div>
          <StatusBadge :status="proposal.status" />
        </div>
        <p class="pre-line small">{{ proposal.description }}</p>
        <p class="small muted">Enviada el {{ formatDateTime(proposal.createdAt) }}</p>
      </li>
    </ul>
  </section>
</template>

<style scoped>
.proposals-title {
  margin: var(--space-8) 0 var(--space-4);
}

.proposal-list {
  list-style: none;
  margin: 0;
  padding: 0;
}
</style>
