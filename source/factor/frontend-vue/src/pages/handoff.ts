export interface Fund { name: string; risk: number; asset: string }
export interface Factor { code: string; name: string; kind: string; unit: string; version: number }
interface Item { code: string; ppm: number }
interface Signal { factor: Factor; asOf: string; start: string; end: string; direction: string; grades: (Item & { value: string; score: number })[] }
export interface Packet {
  digest: string
  body: { release: string; basket: { name: string; items: Item[] }; signal?: Signal }
}
export interface Entry {
  packet: Packet; received: string; origin: string; operator: string; strategyId?: number; backtestId?: number
  productId?: number; productName?: string; productStatus?: string; profit?: number; drawdown?: number
}
export interface LanStatus { mode: string; message: string; received?: number; waiting?: number; latest?: string }
export interface Inbox { lan?: LanStatus; feedback?: Record<string, { label: string; profit?: number; drawdown?: number; updated: string }>; research?: Entry[]; factors?: Factor[]; funds: Record<string, Fund>; signals: Entry[] }
export function savePacket(packet: Packet) {
  const link = document.createElement('a')
  const data = new Blob([JSON.stringify(packet, null, 2)], {type:'application/json'})
  link.href = URL.createObjectURL(data)
  link.download = `因子方案-${packet.digest.slice(0, 12)}.json`
  link.click()
  setTimeout(() => URL.revokeObjectURL(link.href), 1000)
}
export async function readFile(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  input.value = ''
  if (!file) return
  if (file.size > 65536 || !file.name.toLowerCase().endsWith('.json')) throw new Error('请选择不超过 64 KB 的 JSON 交接文件')
  return {file: await file.text()}
}
export function label(row: Entry) {
  const s = row.packet.body.signal
  return [row.packet.body.basket.name, s?.factor.name, s?.asOf, row.packet.digest.slice(0, 8)].filter(Boolean).join(' · ')
}
