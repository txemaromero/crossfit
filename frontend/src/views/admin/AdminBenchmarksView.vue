<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import * as benchmarksApi from '@/api/benchmarks'
import ConfirmDialog from '@/components/ConfirmDialog.vue'
import EmptyState from '@/components/EmptyState.vue'
import ErrorState from '@/components/ErrorState.vue'
import FormField from '@/components/FormField.vue'
import LoadingState from '@/components/LoadingState.vue'
import ModalDialog from '@/components/ModalDialog.vue'
import TypeBadge from '@/components/TypeBadge.vue'
import { useBenchmarksStore } from '@/stores/benchmarks'
import { useUiStore } from '@/stores/ui'
import { optionsOf, WOD_TYPE_LABELS } from '@/utils/labels'
import { validateWorkout } from '@/utils/validation'

const benchmarks = useBenchmarksStore()
const ui = useUiStore()

onMounted(benchmarks.fetchAll)

const emptyForm = () => ({ name: '', description: '', type: 'FOR_TIME' })
const editing = ref(null)
const formOpen = ref(false)
const form = reactive(emptyForm())
const errors = ref({})
const saving = ref(false)
const creating = computed(() => editing.value == null)

function openCreate() {
  editing.value = null
  Object.assign(form, emptyForm())
  errors.value = {}
  formOpen.value = true
}

function openEdit(benchmark) {
  editing.value = benchmark
  Object.assign(form, {
    name: benchmark.name,
    description: benchmark.description,
    type: benchmark.type,
  })
  errors.value = {}
  formOpen.value = true
}

async function save() {
  errors.value = validateWorkout(form)
  if (Object.keys(errors.value).length > 0) return
  saving.value = true
  const body = { name: form.name.trim(), description: form.description.trim(), type: form.type }
  try {
    if (creating.value) {
      await benchmarksApi.createBenchmark(body)
      ui.success('Benchmark creado')
    } else {
      await benchmarksApi.updateBenchmark(editing.value.id, body)
      ui.success('Benchmark actualizado')
    }
    formOpen.value = false
    await benchmarks.fetchAll()
  } catch (e) {
    errors.value = e.fieldErrors ?? {}
    if (Object.keys(errors.value).length === 0) ui.error(e.message)
  } finally {
    saving.value = false
  }
}

const toDelete = ref(null)
const deleting = ref(false)

async function confirmDelete() {
  deleting.value = true
  try {
    await benchmarksApi.deleteBenchmark(toDelete.value.id)
    ui.success('Benchmark eliminado')
    toDelete.value = null
    await benchmarks.fetchAll()
  } catch (e) {
    ui.error(e.message)
  } finally {
    deleting.value = false
  }
}
</script>

<template>
  <section>
    <header class="page-header">
      <div>
        <h1>Gestión de benchmarks</h1>
        <p>WODs de referencia disponibles para los atletas</p>
      </div>
      <button type="button" class="btn btn-primary" @click="openCreate">Nuevo benchmark</button>
    </header>

    <LoadingState v-if="benchmarks.loading && benchmarks.items.length === 0" />
    <ErrorState
      v-else-if="benchmarks.error"
      :error="benchmarks.error"
      @retry="benchmarks.fetchAll"
    />
    <EmptyState v-else-if="benchmarks.items.length === 0" title="No hay benchmarks">
      <button type="button" class="btn btn-primary" @click="openCreate">Crear benchmark</button>
    </EmptyState>
    <div v-else class="table-wrapper">
      <table class="table">
        <thead>
          <tr>
            <th scope="col">Nombre</th>
            <th scope="col">Tipo</th>
            <th scope="col">Descripción</th>
            <th scope="col"><span class="sr-only">Acciones</span></th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="benchmark in benchmarks.items" :key="benchmark.id">
            <td>{{ benchmark.name }}</td>
            <td><TypeBadge :type="benchmark.type" /></td>
            <td class="muted description-cell">{{ benchmark.description }}</td>
            <td class="actions">
              <button type="button" class="btn btn-ghost btn-sm" @click="openEdit(benchmark)">
                Editar
              </button>
              <button type="button" class="btn btn-ghost btn-sm" @click="toDelete = benchmark">
                Eliminar
              </button>
            </td>
          </tr>
        </tbody>
      </table>
    </div>

    <ModalDialog
      :open="formOpen"
      :title="creating ? 'Nuevo benchmark' : `Editar ${editing?.name}`"
      :busy="saving"
      @close="formOpen = false"
    >
      <form id="benchmark-form" class="stack" novalidate @submit.prevent="save">
        <div class="form-grid form-grid-2">
          <FormField v-slot="{ attrs }" label="Nombre" :error="errors.name">
            <input v-model="form.name" v-bind="attrs" class="input" name="name" />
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
          ></textarea>
        </FormField>
      </form>
      <template #footer>
        <button
          type="button"
          class="btn btn-secondary"
          :disabled="saving"
          @click="formOpen = false"
        >
          Cancelar
        </button>
        <button type="submit" form="benchmark-form" class="btn btn-primary" :disabled="saving">
          {{ saving ? 'Guardando…' : creating ? 'Crear benchmark' : 'Guardar cambios' }}
        </button>
      </template>
    </ModalDialog>

    <ConfirmDialog
      :open="toDelete != null"
      title="Eliminar benchmark"
      :message="`Se eliminará «${toDelete?.name ?? ''}» y todos los resultados de los atletas en él.`"
      :busy="deleting"
      @confirm="confirmDelete"
      @cancel="toDelete = null"
    />
  </section>
</template>

<style scoped>
.description-cell {
  max-width: 420px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
</style>
