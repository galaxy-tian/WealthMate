import { computed, onScopeDispose, ref, shallowRef, watch } from 'vue'
import { useRoute } from 'vue-router'

// A route parameter change can reuse a mounted view. Keep the rendered data and the
// actions tied to one load, including when the user goes A → B → A while a dialog is open.
export function useRecordDetail<T>(fetchRecord: (id: number) => Promise<T>) {
  const route = useRoute()
  const routeName = route.name
  const component = route.matched?.[route.matched.length - 1]?.components?.default
  const id = computed(() => {
    if (route.name !== routeName && (!component || component !== route.matched?.[route.matched.length - 1]?.components?.default)) return NaN
    const value = String(route.params.id || '')
    return /^\d+$/.test(value) ? Number(value) : NaN
  })
  const record = shallowRef<T | null>(null)
  const loading = ref(false)
  let version = 0
  let disposed = false

  async function refresh() {
    if (disposed) return
    const request = ++version
    const key = id.value
    record.value = null
    loading.value = Number.isSafeInteger(key) && key > 0
    if (!loading.value) return
    try {
      const data = await fetchRecord(key)
      if (version === request && key === id.value) record.value = data
    } catch {
      // http reports the request error. A failed refresh must never revive a stale record.
      if (version === request) record.value = null
    } finally {
      if (version === request) loading.value = false
    }
  }

  function capture() {
    const key = id.value
    const request = version
    const source = record.value
    return { key, current: () => !!source && !disposed && version === request && key === id.value && source === record.value }
  }

  watch(id, refresh, { immediate: true, flush: 'sync' })
  onScopeDispose(() => { disposed = true; ++version })
  return { id, record, loading, refresh, capture }
}
