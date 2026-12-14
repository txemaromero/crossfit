import { describe, expect, it } from 'vitest'
import { useAsync } from './useAsync'
import { usePagination } from './usePagination'

function deferred() {
  let resolve
  const promise = new Promise((r) => {
    resolve = r
  })
  return { promise, resolve }
}

describe('useAsync', () => {
  it('exposes data and loading state', async () => {
    const { data, loading, error, run } = useAsync(async (value) => value * 2)

    const pending = run(21)
    expect(loading.value).toBe(true)
    await expect(pending).resolves.toBe(42)

    expect(data.value).toBe(42)
    expect(loading.value).toBe(false)
    expect(error.value).toBeNull()
  })

  it('keeps errors without throwing', async () => {
    const { data, error, run } = useAsync(
      async () => {
        throw new Error('Sin conexión')
      },
      { initialData: [] },
    )

    await expect(run()).resolves.toBeUndefined()

    expect(error.value.message).toBe('Sin conexión')
    expect(data.value).toEqual([])
  })

  it('ignores responses of outdated calls', async () => {
    const slow = deferred()
    const fast = deferred()
    const calls = [slow.promise, fast.promise]
    const { data, loading, run } = useAsync(() => calls.shift())

    const first = run()
    const second = run()
    fast.resolve('nuevo')
    await second
    slow.resolve('viejo')
    await first

    expect(data.value).toBe('nuevo')
    expect(loading.value).toBe(false)
  })

  it('can start immediately', async () => {
    const { data } = useAsync(async () => 'listo', { immediate: true })
    await Promise.resolve()
    await Promise.resolve()

    expect(data.value).toBe('listo')
  })
})

describe('usePagination', () => {
  it('builds the query parameters', () => {
    const pagination = usePagination({ size: 10, sort: 'date,desc' })

    expect(pagination.params.value).toEqual({ page: 0, size: 10, sort: 'date,desc' })
    pagination.setPage(2)
    expect(pagination.params.value.page).toBe(2)
    pagination.setPage(-1)
    expect(pagination.page.value).toBe(0)
    expect(usePagination().params.value).toEqual({ page: 0, size: 20 })
  })

  it('stores the metadata and moves back when the page disappears', () => {
    const pagination = usePagination()
    pagination.setPage(3)

    pagination.update({ totalPages: 2, totalElements: 30 })

    expect(pagination.page.value).toBe(1)
    expect(pagination.totalElements.value).toBe(30)
    pagination.update({ totalPages: 0, totalElements: 0 })
    expect(pagination.page.value).toBe(1)
  })

  it('tells whether reset changed the page', () => {
    const pagination = usePagination()

    expect(pagination.reset()).toBe(false)
    pagination.setPage(4)
    expect(pagination.reset()).toBe(true)
    expect(pagination.page.value).toBe(0)
  })
})
