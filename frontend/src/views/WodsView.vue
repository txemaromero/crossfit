<script setup>
import { reactive, watch } from 'vue'
import * as wodsApi from '@/api/wods'
import EmptyState from '@/components/EmptyState.vue'
import ErrorState from '@/components/ErrorState.vue'
import FormField from '@/components/FormField.vue'
import LoadingState from '@/components/LoadingState.vue'
import Pagination from '@/components/Pagination.vue'
import WodCard from '@/components/WodCard.vue'
import { useAsync } from '@/composables/useAsync'
import { usePagination } from '@/composables/usePagination'
import { optionsOf, WOD_TYPE_LABELS } from '@/utils/labels'

const filters = reactive({ from: '', to: '', type: '' })
const pagination = usePagination({ size: 10, sort: 'date,desc' })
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

function clearFilters() {
  Object.assign(filters, { from: '', to: '', type: '' })
}
</script>

<template>
  <section>
    <header class="page-header">
      <div>
        <h1>WODs</h1>
        <p>Catálogo de entrenamientos programados</p>
      </div>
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
      <button type="button" class="btn btn-secondary" @click="clearFilters">Limpiar filtros</button>
    </div>

    <LoadingState v-if="loading && !data" />
    <ErrorState v-else-if="error" :error="error" @retry="run" />
    <EmptyState
      v-else-if="data && data.content.length === 0"
      title="No hay WODs que coincidan"
      description="Prueba con otro rango de fechas u otro tipo."
    />
    <template v-else-if="data">
      <div class="stack" :aria-busy="loading">
        <WodCard v-for="wod in data.content" :key="wod.id" :wod="wod" show-date />
      </div>
      <Pagination
        :page="pagination.page.value"
        :total-pages="pagination.totalPages.value"
        @update:page="pagination.setPage"
      />
    </template>
  </section>
</template>
