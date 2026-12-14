<script setup>
import { computed, reactive, ref, watch } from 'vue'
import * as usersApi from '@/api/users'
import ConfirmDialog from '@/components/ConfirmDialog.vue'
import EmptyState from '@/components/EmptyState.vue'
import ErrorState from '@/components/ErrorState.vue'
import FormField from '@/components/FormField.vue'
import LoadingState from '@/components/LoadingState.vue'
import ModalDialog from '@/components/ModalDialog.vue'
import Pagination from '@/components/Pagination.vue'
import { useAsync } from '@/composables/useAsync'
import { usePagination } from '@/composables/usePagination'
import { useAuthStore } from '@/stores/auth'
import { useUiStore } from '@/stores/ui'
import { labelOf, optionsOf, ROLE_LABELS } from '@/utils/labels'
import { toOptionalNumber, validateUser } from '@/utils/validation'

const SEARCH_DELAY_MS = 300

const auth = useAuthStore()
const ui = useUiStore()

const search = ref('')
const pagination = usePagination({ size: 15, sort: 'name' })
const { data, loading, error, run } = useAsync(async () => {
  const page = await usersApi.listUsers({
    q: search.value.trim() || undefined,
    ...pagination.params.value,
  })
  pagination.update(page)
  return page
})

let searchTimer = null
watch(search, () => {
  clearTimeout(searchTimer)
  searchTimer = setTimeout(() => {
    if (!pagination.reset()) run()
  }, SEARCH_DELAY_MS)
})
watch(pagination.page, run)
run()

const emptyForm = () => ({
  name: '',
  email: '',
  password: '',
  role: 'USER',
  weight: '',
  height: '',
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

function openEdit(user) {
  editing.value = user
  Object.assign(form, emptyForm(), {
    name: user.name,
    email: user.email,
    role: user.role,
    weight: user.weight != null ? String(user.weight) : '',
    height: user.height != null ? String(user.height) : '',
  })
  errors.value = {}
  formOpen.value = true
}

async function save() {
  errors.value = validateUser(form, { creating: creating.value })
  if (Object.keys(errors.value).length > 0) return
  saving.value = true
  const body = {
    name: form.name.trim(),
    role: form.role,
    weight: toOptionalNumber(form.weight),
    height: toOptionalNumber(form.height),
  }
  try {
    if (creating.value) {
      await usersApi.createUser({ ...body, email: form.email.trim(), password: form.password })
      ui.success('Usuario creado')
    } else {
      await usersApi.updateUser(editing.value.id, body)
      ui.success('Usuario actualizado')
    }
    formOpen.value = false
    await run()
  } catch (e) {
    errors.value = e.status === 409 && creating.value ? { email: e.message } : (e.fieldErrors ?? {})
    if (!(e.status === 409 && creating.value) && Object.keys(e.fieldErrors ?? {}).length === 0) {
      ui.error(e.message)
    }
  } finally {
    saving.value = false
  }
}

const toDelete = ref(null)
const deleting = ref(false)

async function confirmDelete() {
  deleting.value = true
  try {
    await usersApi.deleteUser(toDelete.value.id)
    ui.success(`${toDelete.value.name} y todos sus datos se han eliminado`)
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
        <h1>Usuarios</h1>
        <p>Atletas y administradores del box</p>
      </div>
      <button type="button" class="btn btn-primary" @click="openCreate">Nuevo usuario</button>
    </header>

    <div class="toolbar" role="search">
      <FormField v-slot="{ attrs }" label="Buscar">
        <input
          v-model="search"
          v-bind="attrs"
          class="input"
          type="search"
          placeholder="Nombre o email"
        />
      </FormField>
    </div>

    <LoadingState v-if="loading && !data" />
    <ErrorState v-else-if="error" :error="error" @retry="run" />
    <EmptyState
      v-else-if="data && data.content.length === 0"
      title="No hay usuarios que coincidan con la búsqueda"
    />
    <template v-else-if="data">
      <div class="table-wrapper" :aria-busy="loading">
        <table class="table">
          <thead>
            <tr>
              <th scope="col">Nombre</th>
              <th scope="col">Email</th>
              <th scope="col">Rol</th>
              <th scope="col">Peso</th>
              <th scope="col">Altura</th>
              <th scope="col"><span class="sr-only">Acciones</span></th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="user in data.content" :key="user.id">
              <td>
                {{ user.name }}
                <span v-if="user.id === auth.user?.id" class="badge">Tú</span>
                <span
                  v-if="user.emailVerified === false"
                  class="badge badge-unverified"
                  title="Todavía no ha abierto el enlace del email de confirmación"
                  >Sin confirmar</span
                >
              </td>
              <td>{{ user.email }}</td>
              <td>{{ labelOf(ROLE_LABELS, user.role) }}</td>
              <td>{{ user.weight != null ? `${user.weight} kg` : '—' }}</td>
              <td>{{ user.height != null ? `${user.height} cm` : '—' }}</td>
              <td class="actions">
                <button type="button" class="btn btn-ghost btn-sm" @click="openEdit(user)">
                  Editar
                </button>
                <button
                  type="button"
                  class="btn btn-ghost btn-sm"
                  :disabled="user.id === auth.user?.id"
                  :title="
                    user.id === auth.user?.id ? 'No puedes eliminar tu propia cuenta' : undefined
                  "
                  @click="toDelete = user"
                >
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
      :title="creating ? 'Nuevo usuario' : `Editar a ${editing?.name}`"
      :busy="saving"
      @close="formOpen = false"
    >
      <form id="user-form" class="stack" novalidate @submit.prevent="save">
        <FormField v-slot="{ attrs }" label="Nombre" :error="errors.name">
          <input v-model="form.name" v-bind="attrs" class="input" name="name" />
        </FormField>
        <FormField
          v-slot="{ attrs }"
          label="Email"
          :error="errors.email"
          :hint="creating ? '' : 'El email no se puede modificar'"
        >
          <input
            v-model="form.email"
            v-bind="attrs"
            class="input"
            type="email"
            name="email"
            :readonly="!creating"
          />
        </FormField>
        <FormField
          v-if="creating"
          v-slot="{ attrs }"
          label="Contraseña"
          :error="errors.password"
          hint="Entre 8 y 72 caracteres"
        >
          <input
            v-model="form.password"
            v-bind="attrs"
            class="input"
            type="password"
            name="password"
            autocomplete="new-password"
          />
        </FormField>
        <FormField v-slot="{ attrs }" label="Rol" :error="errors.role">
          <select v-model="form.role" v-bind="attrs" class="input" name="role">
            <option
              v-for="option in optionsOf(ROLE_LABELS)"
              :key="option.value"
              :value="option.value"
            >
              {{ option.label }}
            </option>
          </select>
        </FormField>
        <div class="form-grid form-grid-2">
          <FormField v-slot="{ attrs }" label="Peso (kg)" :error="errors.weight" hint="Opcional">
            <input v-model="form.weight" v-bind="attrs" class="input" inputmode="decimal" />
          </FormField>
          <FormField v-slot="{ attrs }" label="Altura (cm)" :error="errors.height" hint="Opcional">
            <input v-model="form.height" v-bind="attrs" class="input" inputmode="decimal" />
          </FormField>
        </div>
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
        <button type="submit" form="user-form" class="btn btn-primary" :disabled="saving">
          {{ saving ? 'Guardando…' : creating ? 'Crear usuario' : 'Guardar cambios' }}
        </button>
      </template>
    </ModalDialog>

    <ConfirmDialog
      :open="toDelete != null"
      title="Eliminar usuario"
      :message="`Se eliminará a ${toDelete?.name ?? ''} junto con todos sus resultados, récords y propuestas. Esta acción no se puede deshacer.`"
      :busy="deleting"
      @confirm="confirmDelete"
      @cancel="toDelete = null"
    />
  </section>
</template>

<style scoped>
.badge-unverified {
  background: var(--color-warning-bg);
  border-color: var(--color-warning-border);
  color: var(--color-warning);
}
</style>
