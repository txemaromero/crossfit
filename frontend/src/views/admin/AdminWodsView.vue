<script setup>
import { computed, reactive, ref, watch } from 'vue'
import * as wodsApi from '@/api/wods'
import ConfirmDialog from '@/components/ConfirmDialog.vue'
import EmptyState from '@/components/EmptyState.vue'
import ErrorState from '@/components/ErrorState.vue'
import FormField from '@/components/FormField.vue'
import LoadingState from '@/components/LoadingState.vue'
import ModalDialog from '@/components/ModalDialog.vue'
import Pagination from '@/components/Pagination.vue'
import TypeBadge from '@/components/TypeBadge.vue'
import { useAsync } from '@/composables/useAsync'
import { usePagination } from '@/composables/usePagination'
import { useUiStore } from '@/stores/ui'
import { formatShortDate, todayIso } from '@/utils/dates'
import { optionsOf, WOD_TYPE_LABELS } from '@/utils/labels'
import { validateWorkout } from '@/utils/validation'

const ui = useUiStore()

const filters = reactive({ from: '', to: '', type: '' })
const pagination = usePagination({ size: 15, sort: 'date,desc' })
const { data, loading, error, run } = useAsync(async () => {
  const page = await wodsApi.listWods({ ...filters, ...pagination.params.value })
  pagination.update(page)
  return page
})

watch(
  () => ({ ...filters }),
  () => {
    if (!pagination.reset()) run()
  },
)
watch(pagination.page, run)
run()

const emptyForm = () => ({
  name: '',
  description: '',
  type: 'FOR_TIME',
  date: todayIso(),
  approved: true,
})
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

function openEdit(wod) {
  editing.value = wod
  Object.assign(form, {
    name: wod.name,
    description: wod.description,
    type: wod.type,
    date: wod.date,
    approved: wod.approved,
  })
  errors.value = {}
  formOpen.value = true
}

async function save() {
  errors.value = validateWorkout(form, { requireDate: true })
  if (Object.keys(errors.value).length > 0) return
  saving.value = true
  const body = {
    name: form.name.trim(),
    description: form.description.trim(),
    type: form.type,
    date: form.date,
    approved: form.approved,
  }
  try {
    if (creating.value) {
      await wodsApi.createWod(body)
      ui.success('WOD creado')
    } else {
      await wodsApi.updateWod(editing.value.id, body)
      ui.success('WOD actualizado')
    }
    formOpen.value = false
    await run()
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
    await wodsApi.deleteWod(toDelete.value.id)
    ui.success('WOD eliminado')
    toDelete.value = null
    await run()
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
        <h1>Gestión de WODs</h1>
        <p>Programación del box, incluidos los borradores</p>
      </div>
      <button type="button" class="btn btn-primary" @click="openCreate">Nuevo WOD</button>
    </header>

    <div class="card toolbar" role="search">
      <FormField v-slot="{ attrs }" label="Desde">
        <input v-model="filters.from" v-bind="attrs" class="input" type="date" />
      </FormField>
      <FormField v-slot="{ attrs }" label="Hasta">
        <input v-model="filters.to" v-bind="attrs" class="input" type="date" />
      </FormField>
      <FormField v-slot="{ attrs }" label="Tipo">
        <select v-model="filters.type" v-bind="attrs" class="input">
          <option value="">Todos</option>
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

    <LoadingState v-if="loading && !data" />
    <ErrorState v-else-if="error" :error="error" @retry="run" />
    <EmptyState v-else-if="data && data.content.length === 0" title="No hay WODs con estos filtros">
      <button type="button" class="btn btn-primary" @click="openCreate">Crear WOD</button>
    </EmptyState>
    <template v-else-if="data">
      <div class="table-wrapper" :aria-busy="loading">
        <table class="table">
          <thead>
            <tr>
              <th scope="col">Fecha</th>
              <th scope="col">Nombre</th>
              <th scope="col">Tipo</th>
              <th scope="col">Estado</th>
              <th scope="col"><span class="sr-only">Acciones</span></th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="wod in data.content" :key="wod.id">
              <td>{{ formatShortDate(wod.date) }}</td>
              <td>{{ wod.name }}</td>
              <td><TypeBadge :type="wod.type" /></td>
              <td>
                <span class="badge">{{ wod.approved ? 'Publicado' : 'Borrador' }}</span>
              </td>
              <td class="actions">
                <button type="button" class="btn btn-ghost btn-sm" @click="openEdit(wod)">
                  Editar
                </button>
                <button type="button" class="btn btn-ghost btn-sm" @click="toDelete = wod">
                  Eliminar
                </button>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
      <Pagination
        :page="pagination.page.value"
        :total-pages="pagination.totalPages.value"
        @update:page="pagination.setPage"
      />
    </template>

    <ModalDialog
      :open="formOpen"
      :title="creating ? 'Nuevo WOD' : `Editar ${editing?.name}`"
      :busy="saving"
      @close="formOpen = false"
    >
      <form id="wod-form" class="stack" novalidate @submit.prevent="save">
        <FormField v-slot="{ attrs }" label="Nombre" :error="errors.name">
          <input v-model="form.name" v-bind="attrs" class="input" name="name" />
        </FormField>
        <div class="form-grid form-grid-2">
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
          <FormField v-slot="{ attrs }" label="Fecha" :error="errors.date">
            <input v-model="form.date" v-bind="attrs" class="input" type="date" name="date" />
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
        <label class="checkbox">
          <input v-model="form.approved" type="checkbox" name="approved" />
          Publicado (visible para los atletas)
        </label>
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
        <button type="submit" form="wod-form" class="btn btn-primary" :disabled="saving">
          {{ saving ? 'Guardando…' : creating ? 'Crear WOD' : 'Guardar cambios' }}
        </button>
      </template>
    </ModalDialog>

    <ConfirmDialog
      :open="toDelete != null"
      title="Eliminar WOD"
      :message="`Se eliminará «${toDelete?.name ?? ''}» y todos los resultados registrados en él.`"
      :busy="deleting"
      @confirm="confirmDelete"
      @cancel="toDelete = null"
    />
  </section>
</template>
