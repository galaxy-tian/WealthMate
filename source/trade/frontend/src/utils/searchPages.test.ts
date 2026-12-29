import { expect, it } from 'vitest'
import { collectPages } from './searchPages'

it('includes matches on later pages when the view has its own local filters', async () => {
  const values = ['AB','ABC','ACB','ABCD','EABC']
  const result = await collectPages(async pageNo => ({data:{pageNo, pageSize:2, total:values.length,
    records:values.slice((pageNo-1)*2,pageNo*2)}}))
  expect(result.filter(v => v.includes('AB'))).toEqual(['AB','ABC','ABCD','EABC'])
})
it('does not duplicate a page when a server clamps a page number', async () => {
  const result = await collectPages(async () => ({data:{pageNo:1, pageSize:1, total:2, records:['AB']}}))
  expect(result).toEqual(['AB'])
})
