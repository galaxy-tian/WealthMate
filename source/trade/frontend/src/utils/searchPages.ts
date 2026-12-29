import type { PageResult } from '@/types/common'

/** For tables that apply secondary filters locally, include every server page before filtering. */
export async function collectPages<T>(read: (pageNo:number) => Promise<{data:PageResult<T>}>) {
  const rows: T[] = []
  for (let page = 1; ; page++) {
    const { data } = await read(page)
    if (!data.records.length || (data.pageNo && data.pageNo < page)) break
    rows.push(...data.records)
    if (!Number.isFinite(Number(data.total)) || rows.length >= data.total) break
  }
  return rows
}
