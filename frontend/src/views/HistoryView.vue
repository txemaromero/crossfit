<script setup>
import { ref, watch } from 'vue'
import * as resultsApi from '@/api/results'
import ConfirmDialog from '@/components/ConfirmDialog.vue'
import EmptyState from '@/components/EmptyState.vue'
import ErrorState from '@/components/ErrorState.vue'
import LoadingState from '@/components/LoadingState.vue'
import Pagination from '@/components/Pagination.vue'
import TypeBadge from '@/components/TypeBadge.vue'
import { useAsync } from '@/composables/useAsync'
import { usePagination } from '@/composables/usePagination'
import { useUiStore } from '@/stores/ui'
import { useWodsStore } from '@/stores/wods'
import { formatDateTime, formatShortDate } from '@/utils/dates'

const ui = useUiStore()
const wodsStore = useWodsStore()
const pagination = usePagination({ size: 15, sort: 'createdAt,desc' })
const { data, loading, error, run } = useAsync(async () => {
  const page = await resultsApi.listMyResults(pagination.params.value)
  pagination.update(page)
  return page
})

watch(pagination.page, run)
run()

const toDelete = ref(null)
const deleting = ref(false)

async function confirmDelete() {
  deleting.value = true
  try {
    await resultsApi.deleteResult(toDelete.value.id)
    wodsStore.forgetResult(toDelete.value.wodId)
    ui.success('Resultado eliminado')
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
        <h1>Historial</h1>
        <p>Todos tus resultados en WODs</p>
      </div>
    </header>

    <LoadingState v-if="loading && !data" />
    <ErrorState v-else-if="error" :error="error" @retry="run" />
    <EmptyState
      v-else-if="data && data.content.length === 0"
      title="Todavía no has registrado ningún resultado"
      description="Cuando completes un WOD, añade tu resultado para seguir tu progreso."
    >
      <RouterLink :to="{ name: 'today' }" class="btn btn-primary">Ver el WOD del día</RouterLink>
    </EmptyState>
    <template v-else-if="data">
      <p class="small muted history-count">{{ data.totalElements }} resultados</p>
      <div class="table-wrapper" :aria-busy="loading">
        <table class="table">
          <thead>
            <tr>
              <th scope="col">WOD</th>
              <th scope="col">Tipo</th>
              <th scope="col">Fecha del WOD</th>
              <th scope="col">Resultado</th>
              <th scope="col">Registrado</th>
              <th scope="col"><span class="sr-only">Acciones</span></th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="result in data.content" :key="result.id">
              <td>{{ result.wodName }}</td>
              <td><TypeBadge :type="result.wodType" /></td>
              <td>{{ formatShortDate(result.wodDate) }}</td>
              <td class="mono">{{ result.result }}</td>
              <td class="muted">{{ formatDateTime(result.createdAt) }}</td>
              <td class="actions">
                <RouterLink
                  :to="{ name: 'wod-result', params: { id: result.wodId } }"
                  class="btn btn-ghost btn-sm"
                >
                  Editar
                </RouterLink>
                <button type="button" class="btn btn-ghost btn-sm" @click="toDelete = result">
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

    <ConfirmDialog
      :open="toDelete != null"
      title="Eliminar resultado"
      :message="`Se eliminará tu resultado en «${toDelete?.wodName ?? ''}».`"
      :busy="deleting"
      @confirm="confirmDelete"
      @cancel="toDelete = null"
    />
  </section>
</template>

<style scoped>
.history-count {
  margin-bottom: var(--space-3);
}
</style>
