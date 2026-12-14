<script setup>
import { onMounted, ref, watch } from 'vue'
import * as proposalsApi from '@/api/proposals'
import { listAllUsers } from '@/api/users'
import ConfirmDialog from '@/components/ConfirmDialog.vue'
import EmptyState from '@/components/EmptyState.vue'
import ErrorState from '@/components/ErrorState.vue'
import FormField from '@/components/FormField.vue'
import LoadingState from '@/components/LoadingState.vue'
import ModalDialog from '@/components/ModalDialog.vue'
import Pagination from '@/components/Pagination.vue'
import StatusBadge from '@/components/StatusBadge.vue'
import TypeBadge from '@/components/TypeBadge.vue'
import { useAsync } from '@/composables/useAsync'
import { usePagination } from '@/composables/usePagination'
import { useUiStore } from '@/stores/ui'
import { formatDateTime, formatLongDate, todayIso } from '@/utils/dates'

const STATUS_FILTERS = [
  { value: 'PENDING', label: 'Pendientes' },
  { value: 'APPROVED', label: 'Aprobadas' },
  { value: 'REJECTED', label: 'Rechazadas' },
  { value: '', label: 'Todas' },
]

const ui = useUiStore()

const status = ref('PENDING')
const pagination = usePagination({ size: 10, sort: 'createdAt,desc' })
const { data, loading, error, run } = useAsync(async () => {
  const page = await proposalsApi.listProposals({
    status: status.value,
    ...pagination.params.value,
  })
  pagination.update(page)
  return page
})

/** Authors' names, taken from the user list of user-service (the proposals only carry the user id). */
const authors = ref(new Map())
onMounted(async () => {
  try {
    const users = await listAllUsers()
    authors.value = new Map(users.map((user) => [user.id, user.name]))
  } catch (e) {
    ui.error(`No se han podido cargar los autores: ${e.message}`)
  }
})

function authorOf(proposal) {
  return authors.value.get(proposal.userId) ?? `Usuario #${proposal.userId}`
}

watch(status, () => {
  if (!pagination.reset()) run()
})
watch(pagination.page, run)
run()

const toApprove = ref(null)
const approveDate = ref(todayIso())
const approving = ref(false)

function openApprove(proposal) {
  approveDate.value = todayIso()
  toApprove.value = proposal
}

async function approve() {
  approving.value = true
  try {
    const response = await proposalsApi.approveProposal(toApprove.value.id, approveDate.value)
    ui.success(
      `Propuesta aprobada: WOD «${response.wod.name}» programado para el ${formatLongDate(response.wod.date)}`,
    )
    toApprove.value = null
    await run()
  } catch (e) {
    ui.error(e.message)
  } finally {
    approving.value = false
  }
}

const toReject = ref(null)
const rejecting = ref(false)

async function reject() {
  rejecting.value = true
  try {
    await proposalsApi.rejectProposal(toReject.value.id)
    ui.success('Propuesta rechazada')
    toReject.value = null
    await run()
  } catch (e) {
    ui.error(e.message)
  } finally {
    rejecting.value = false
  }
}
</script>

<template>
  <section>
    <header class="page-header">
      <div>
        <h1>Propuestas</h1>
        <p>WODs sugeridos por los atletas</p>
      </div>
    </header>

    <div class="toolbar">
      <FormField v-slot="{ attrs }" label="Estado">
        <select v-model="status" v-bind="attrs" class="input">
          <option v-for="option in STATUS_FILTERS" :key="option.value" :value="option.value">
            {{ option.label }}
          </option>
        </select>
      </FormField>
    </div>

    <LoadingState v-if="loading && !data" />
    <ErrorState v-else-if="error" :error="error" @retry="run" />
    <EmptyState
      v-else-if="data && data.content.length === 0"
      title="No hay propuestas en este estado"
    />
    <template v-else-if="data">
      <ul class="stack proposal-list" :aria-busy="loading">
        <li v-for="proposal in data.content" :key="proposal.id" class="card stack-sm">
          <div class="row-between">
            <div class="row">
              <strong>{{ proposal.name }}</strong>
              <TypeBadge :type="proposal.type" />
            </div>
            <StatusBadge :status="proposal.status" />
          </div>
          <p class="pre-line small">{{ proposal.description }}</p>
          <div class="row-between">
            <p class="small muted">
              Propuesta por <strong>{{ authorOf(proposal) }}</strong> ·
              {{ formatDateTime(proposal.createdAt) }}
            </p>
            <div v-if="proposal.status === 'PENDING'" class="row">
              <button type="button" class="btn btn-secondary btn-sm" @click="toReject = proposal">
                Rechazar
              </button>
              <button type="button" class="btn btn-primary btn-sm" @click="openApprove(proposal)">
                Aprobar
              </button>
            </div>
          </div>
        </li>
      </ul>
      <Pagination
        :page="pagination.page.value"
        :total-pages="pagination.totalPages.value"
        @update:page="pagination.setPage"
      />
    </template>

    <ModalDialog
      :open="toApprove != null"
      :title="`Aprobar «${toApprove?.name ?? ''}»`"
      :busy="approving"
      @close="toApprove = null"
    >
      <form id="approve-form" class="stack" @submit.prevent="approve">
        <p class="small">
          Se creará un WOD publicado con el nombre, el tipo y la descripción de la propuesta.
        </p>
        <FormField v-slot="{ attrs }" label="Fecha del WOD">
          <input v-model="approveDate" v-bind="attrs" class="input" type="date" required />
        </FormField>
      </form>
      <template #footer>
        <button
          type="button"
          class="btn btn-secondary"
          :disabled="approving"
          @click="toApprove = null"
        >
          Cancelar
        </button>
        <button
          type="submit"
          form="approve-form"
          class="btn btn-primary"
          :disabled="approving || !approveDate"
        >
          {{ approving ? 'Aprobando…' : 'Aprobar y programar' }}
        </button>
      </template>
    </ModalDialog>

    <ConfirmDialog
      :open="toReject != null"
      title="Rechazar propuesta"
      :message="`Se rechazará la propuesta «${toReject?.name ?? ''}» de ${toReject ? authorOf(toReject) : ''}.`"
      confirm-label="Rechazar"
      :busy="rejecting"
      @confirm="reject"
      @cancel="toReject = null"
    />
  </section>
</template>

<style scoped>
.proposal-list {
  list-style: none;
  margin: 0;
  padding: 0;
}
</style>
