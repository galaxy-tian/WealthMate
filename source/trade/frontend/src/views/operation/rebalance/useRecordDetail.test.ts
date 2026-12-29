import { afterEach, describe, expect, it, vi } from 'vitest'
import { effectScope, reactive } from 'vue'
import { useRecordDetail } from './useRecordDetail'

vi.mock('vue-router', () => ({ useRoute: () => route }))
const route = reactive({ name: 'detail', params: { id: '1' } })
const scopes: ReturnType<typeof effectScope>[] = []
afterEach(() => {
  for (const scope of scopes.splice(0)) scope.stop()
  route.name = 'detail'
  route.params.id = '1'
})

function setup() {
  const requests: { id: number; resolve: (value: string) => void; reject: (error: Error) => void }[] = []
  const scope = effectScope()
  scopes.push(scope)
  const state = scope.run(() => useRecordDetail(id => new Promise<string>((resolve, reject) => {
    requests.push({ id, resolve, reject })
  })))!
  return { ...state, requests, scope }
}

describe('调仓详情与异步操作绑定到同一次加载', () => {
  it('下一条加载期间旧响应不能结束加载或填回前一条', async () => {
    const view = setup()
    const beforeLoad = view.capture()
    route.params.id = '2'
    view.requests[0].resolve('old')
    await Promise.resolve()
    expect(view.record.value).toBeNull()
    expect(view.loading.value).toBe(true)
    view.requests[1].resolve('new')
    await Promise.resolve()
    expect(view.record.value).toBe('new')
    expect(view.loading.value).toBe(false)
    expect(beforeLoad.current()).toBe(false)
    expect(view.capture().key).toBe(2)
  })

  it('A → B → A 后，旧确认框和延迟返回的 B 均失效', async () => {
    const view = setup()
    view.requests[0].resolve('first A')
    await Promise.resolve()
    const old = view.capture()
    expect(old.current()).toBe(true)
    route.params.id = '2'
    expect(view.record.value).toBeNull()
    route.params.id = '1'
    expect(view.requests.map(r => r.id)).toEqual([1, 2, 1])
    view.requests[2].resolve('latest A')
    view.requests[1].resolve('late B')
    await Promise.resolve()
    expect(view.record.value).toBe('latest A')
    expect(old.current()).toBe(false)
    expect(view.capture().current()).toBe(true)
  })

  it('非法编号和跳到另一类详情都不应发请求', () => {
    route.params.id = '0'
    const view = setup()
    for (const id of ['not-an-id', '-1', '3.2', '0x12', '1e3', '9007199254740992']) route.params.id = id
    route.name = 'another-page'
    route.params.id = '9'
    expect(view.requests).toHaveLength(0)
    expect(view.loading.value).toBe(false)
    expect(view.capture().current()).toBe(false)
  })

  it('刷新失败清除旧数据，允许重新加载', async () => {
    const view = setup()
    view.requests[0].resolve('stale')
    await Promise.resolve()
    const old = view.capture()
    const refresh = view.refresh()
    view.requests[1].reject(new Error('not available'))
    await refresh
    expect(view.record.value).toBeNull()
    expect(view.loading.value).toBe(false)
    const retry = view.refresh()
    view.requests[2].resolve('fresh')
    await retry
    expect(view.record.value).toBe('fresh')
    expect(old.current()).toBe(false)
  })

  it('离开页面后废弃提交动作及未完成请求', async () => {
    const view = setup()
    view.requests[0].resolve('opened')
    await Promise.resolve()
    const action = view.capture()
    const pending = view.refresh()
    view.scope.stop()
    view.requests[1].resolve('orphaned')
    await pending
    await view.refresh()
    expect(action.current()).toBe(false)
    expect(view.requests).toHaveLength(2)
    expect(view.record.value).toBeNull()
  })
})
