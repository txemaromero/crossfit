<script setup>
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'
import * as resultsApi from '@/api/results'
import * as wodsApi from '@/api/wods'
import ConfirmDialog from '@/components/ConfirmDialog.vue'
import ErrorState from '@/components/ErrorState.vue'
import LoadingState from '@/components/LoadingState.vue'
import ResultForm from '@/components/ResultForm.vue'
import { useAsync } from '@/composables/useAsync'
import { useUiStore } from '@/stores/ui'
import { useWodsStore } from '@/stores/wods'
import { formatDateTime, formatLongDate } from '@/utils/dates'
import { labelOf, WOD_TYPE_LABELS } from '@/utils/labels'

const props = defineProps({
  id: { type: Number, required: true },
})

const router = useRouter()
const ui = useUiStore()
const wodsStore = useWodsStore()

const {
  data: wod,
  loading,
  error,
  run,
} = useAsync(() => wodsApi.getWod(props.id), { immediate: true })

const submitting = ref(false)
const serverErrors = ref({})
const confirmingDelete = ref(false)
const deleting = ref(false)

const heading = computed(() =>
  wod.value
    ? `WOD: ${wod.value.name} · ${labelOf(WOD_TYPE_LABELS, wod.value.type)} · ${formatLongDate(wod.value.date)}`
    : '',
)

function goBack() {
  if (window.history.state?.back) {
    router.back()
  } else {
    router.push({ name: 'today' })
  }
}

async function save(result) {
  submitting.value = true
  serverErrors.value = {}
  try {
    await wodsStore.saveResult(wod.value, result)
    ui.success(wod.value.myResult ? 'Resultado actualizado' : 'Resultado guardado')
    goBack()
  } catch (e) {
    serverErrors.value = e.fieldErrors ?? {}
    if (!e.fieldErrors?.result) ui.error(e.message)
  } finally {
    submitting.value = false
  }
}

async function removeResult() {
  deleting.value = true
  try {
    await resultsApi.deleteResult(wod.value.myResult.id)
    wodsStore.forgetResult(wod.value.id)
    ui.success('Resultado eliminado')
    confirmingDelete.value = false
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
    <LoadingState v-if="loading && !wod" />
    <ErrorState
      v-else-if="error"
      :error="error"
      title="No se ha podido cargar el WOD"
      @retry="run"
    />
    <template v-else-if="wod">
      <header class="page-header">
        <div>
          <h1>{{ wod.myResult ? 'Mi resultado' : 'Introducir resultado' }}</h1>
          <p>{{ heading }}</p>
        </div>
      </header>

      <div class="grid grid-2">
        <article class="card">
          <h2 class="card-title">Descripción</h2>
          <p class="pre-line small">{{ wod.description }}</p>
        </article>

        <article class="card stack">
          <div v-if="wod.myResult" class="row-between">
            <p>
              Registrado: <strong class="mono">{{ wod.myResult.result }}</strong>
              <span class="small muted"> · {{ formatDateTime(wod.myResult.createdAt) }}</span>
            </p>
            <button type="button" class="btn btn-ghost btn-sm" @click="confirmingDelete = true">
              Eliminar
            </button>
          </div>
          <ResultForm
            :type="wod.type"
            :initial-result="wod.myResult?.result ?? ''"
            :submit-label="wod.myResult ? 'Actualizar resultado' : 'Guardar resultado'"
            :submitting="submitting"
            :server-errors="serverErrors"
            @submit="save"
            @cancel="goBack"
          />
        </article>
      </div>

      <ConfirmDialog
        :open="confirmingDelete"
        title="Eliminar resultado"
        message="Se eliminará tu resultado en este WOD. Podrás volver a registrarlo."
        :busy="deleting"
        @confirm="removeResult"
        @cancel="confirmingDelete = false"
      />
    </template>
  </section>
</template>
