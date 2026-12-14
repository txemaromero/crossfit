import { data, http } from './client'

export function listBenchmarks() {
  return data(http.get('/benchmarks'))
}

export function getBenchmark(id) {
  return data(http.get(`/benchmarks/${id}`))
}

/** @param {{name, description, type}} payload */
export function createBenchmark(payload) {
  return data(http.post('/benchmarks', payload))
}

export function updateBenchmark(id, payload) {
  return data(http.put(`/benchmarks/${id}`, payload))
}

export function deleteBenchmark(id) {
  return data(http.delete(`/benchmarks/${id}`))
}

export function registerBenchmarkResult(benchmarkId, result) {
  return data(http.post(`/benchmarks/${benchmarkId}/results`, { result }))
}

/** My results in the benchmark, oldest first, each with its numeric score. */
export function listMyBenchmarkResults(benchmarkId) {
  return data(http.get(`/benchmarks/${benchmarkId}/results/me`))
}

export function deleteBenchmarkResult(id) {
  return data(http.delete(`/benchmark-results/${id}`))
}
