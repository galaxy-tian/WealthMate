import { describe, expect, it } from 'vitest'
import { describeEvidence, parseDetail, coverageText } from './evidence'

describe('只读账务复核', () => {
  it('不把零分母默认值展示成实际覆盖率', () => {
    expect(coverageText({newTraceTotalCount: 0, newTraceCompleteRate: 100})).toBe('无可统计流水')
    expect(coverageText({newTraceTotalCount: 10, newTraceCompleteRate: 80})).toBe('80.00%')
  })
  it('按记录呈现复核人和取得的凭证', () => {
    const result = describeEvidence({status: 'BLOCKED', detailJson: JSON.stringify({reviewer: '复核岗', found_evidence: ['回执','流水'], missing_evidence: ['历史快照']})})
    expect(result).toMatchObject({pending: true, reviewer: '复核岗', found: '回执、流水', missing: '历史快照'})
    expect(result.cash).toContain('待核实')
  })
  it('旧记录无补证清单时保留关联凭证和未知状态', () => {
    expect(parseDetail({detailJson: 'null'})).toEqual({})
    const evidence = describeEvidence({detailJson: '{', orderNo: 'TO100', blockingReasons: 'CASH_EVIDENCE_UNPROVEN'})
    expect(evidence.found).toBe('TO100')
    expect(evidence.missing).toContain('原始资金流水')
    expect(evidence.cash).toContain('待核实')
  })
  it('已复核记录不沿用指定旧编号的警示', () => {
    const facts = describeEvidence({issueCode:'ERR-062',status:'RESOLVED',detailJson:{cash_conclusion:'已核清'}})
    expect(facts.pending).toBe(false)
    expect(facts.cash).toBe('已核清')
  })
})
