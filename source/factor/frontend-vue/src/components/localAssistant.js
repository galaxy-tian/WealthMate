// 内置 AI 问答引擎：不依赖外部 Dify 服务，查询本地因子/基金数据作答。
// aiChat（Dify 代理）失败时由 AiAssistantSidebar 回退调用这里的 answer()。
import { getBaseFactors, getDerivativeFactors, getStyleFactors, getFactorPerformance, getFunds } from '../api'

const cache = { factors: null, performance: null, funds: null, at: 0 }

// 因子清单缓存 5 分钟，避免每次提问都打满接口。
async function loadFactors() {
  if (cache.factors && Date.now() - cache.at < 300000) return cache.factors
  const [base, derived, style] = await Promise.all([
    getBaseFactors({ size: 10000 }).catch(() => ({ items: [] })),
    getDerivativeFactors().catch(() => []),
    getStyleFactors().catch(() => [])
  ])
  const list = [
    ...(base?.items || []),
    ...(Array.isArray(derived) ? derived : []),
    ...(Array.isArray(style) ? style : [])
  ].map(f => ({
    id: String(f.id ?? ''),
    code: f.code || '',
    name: f.name || '',
    type: f.type || (f.factorType || '').toLowerCase() || '',
    formula: f.formula || f.fetchLogic || '',
    description: f.description || ''
  }))
  cache.factors = list
  cache.at = Date.now()
  return list
}

async function loadPerformance() {
  if (cache.performance && Date.now() - cache.at < 300000) return cache.performance
  const list = await getFactorPerformance({}).catch(() => [])
  cache.performance = Array.isArray(list) ? list : []
  return cache.performance
}

async function loadFunds() {
  if (cache.funds && Date.now() - cache.at < 300000) return cache.funds
  const list = await getFunds({ limit: 500 }).catch(() => [])
  cache.funds = Array.isArray(list) ? list : []
  return cache.funds
}

function findFactor(list, text) {
  const t = String(text || '').toLowerCase()
  return list.find(f => f.name && (t.includes(f.name.toLowerCase()) || (f.code && t.includes(f.code.toLowerCase())))
    || f.code && t.includes(f.code.toLowerCase()))
}

// 复合评分等分类说明：直接引用因子库定义，保证与系统内展示一致。
const KNOWLEDGE = [
  {
    keys: ['复合评分', '均衡风格', '动量评分', '稳健评分'],
    answer: () => '复合评分是因子库中的综合评分类别，包含三个因子：\n' +
      '· 动量评分 MOMENTUM = clip(50 + 2 × 近63期收益, 0, 100)，衡量近期涨幅强弱；\n' +
      '· 稳健评分 STABILITY = clip(100 − 2 × 年化波动率 − 最大回撤, 0, 100)，衡量净值平稳程度；\n' +
      '· 均衡风格评分 BALANCED = 0.5 × 动量 + 0.5 × 稳健，是进攻与防守各半的综合分。\n' +
      '分数均在 0 到 100 之间，越高越好。'
  },
  {
    keys: ['动量', 'momentum'],
    answer: () => '动量因子衡量基金近期上涨的强弱：近 63 期（约一个季度）收益越高，动量评分越高。' +
      '系统中的动量评分 = clip(50 + 2 × 近63期收益, 0, 100)，50 分为中性，涨得越多分越高。'
  },
  {
    keys: ['稳健', 'stability', '波动', '回撤'],
    answer: () => '稳健评分衡量基金净值的平稳程度：波动率和最大回撤越小，评分越高。' +
      '系统中的稳健评分 = clip(100 − 2 × 年化波动率 − 最大回撤, 0, 100)，完全平稳时得 100 分。' +
      '年化波动率反映净值起伏大小，最大回撤反映从高点回落的最大幅度。'
  },
  {
    keys: ['夏普', 'sharpe'],
    answer: () => '夏普比率衡量每承担一单位波动所获得的超额收益，本项目采用零无风险利率口径：' +
      '夏普 = 日均收益 × √252 ÷ 日收益标准差。净值完全无波动时不产出夏普值，避免人为虚构。'
  },
  {
    keys: ['因子', 'factor'],
    answer: list => '本系统因子分三类：基础因子（直接从净值计算，如近5/21/63/126/252期收益、年化波动率、最大回撤、夏普比率）、' +
      '衍生因子（基础因子加权组合）、风格因子（衍生因子再加权，如均衡风格评分）。' +
      (list.length ? `当前库中共有 ${list.length} 个因子定义。` : '') +
      '可在「因子查询」页左侧因子树中查看全部分类与因子。'
  },
  {
    keys: ['多因子', '模型', 'ic', '效能'],
    answer: async () => {
      const perf = await loadPerformance()
      const valid = perf.filter(f => f.icMean != null)
      if (!valid.length) return '多因子效能数据暂未加载，请稍后在「多因子分析」页刷新后再试。'
      const best = [...valid].sort((a, b) => b.icMean - a.icMean)[0]
      const avgIc = (valid.reduce((s, f) => s + f.icMean, 0) / valid.length).toFixed(4)
      return `当前多因子模型共 ${valid.length} 个有效因子，平均 IC 为 ${avgIc}。` +
        `IC 最高的因子是「${best.name}」（IC=${Number(best.icMean).toFixed(4)}）。` +
        'IC 越接近 1 说明因子对收益的预测能力越强，详见「多因子分析」页。'
    }
  },
  {
    keys: ['收益', '排名', '表现', '最好', '基金'],
    answer: async () => {
      const [funds, perf] = await Promise.all([loadFunds(), loadPerformance()])
      const ranked = perf.filter(f => f.excessReturn != null).sort((a, b) => b.excessReturn - a.excessReturn)
      const lines = []
      if (ranked.length) {
        lines.push('按超额收益排名前五的因子：')
        ranked.slice(0, 5).forEach((f, i) => lines.push(`${i + 1}. ${f.name}：超额收益 ${Number(f.excessReturn).toFixed(1)}%` +
          (f.monthlyWinRate != null ? `，月度胜率 ${Number(f.monthlyWinRate).toFixed(0)}%` : '')))
      }
      if (funds.length) {
        lines.push(`\n基金库当前共 ${funds.length} 只基金。` +
          '想看具体某只基金的收益与因子数值，请在「因子查询」页选择基金与因子后查询。')
      }
      return lines.length ? lines.join('\n') : '暂未加载到基金或因子效能数据，请确认服务已启动后重试。'
    }
  },
  {
    keys: ['怎么用', '如何', '操作', '步骤', '帮助'],
    answer: () => '使用指引：\n' +
      '1. 「因子查询」：选基金和因子、设置日期区间后点查询，查看因子数值曲线与表格；\n' +
      '2. 「基础因子管理」：维护基础因子定义，查看净值计算记录并重算；\n' +
      '3. 「衍生因子管理」「风格因子管理」：创建和管理加权组合因子；\n' +
      '4. 「多因子分析」：查看因子效能、IC 与时序曲线；\n' +
      '5. 「研究组合分析」：生成配权方案并交接给交易组。'
  }
]

const FALLBACK = '我可以帮你解答因子库相关的问题，试试问：\n' +
  '· 复合评分是怎么计算的？\n· 动量因子和稳健因子是什么含义？\n· 当前多因子模型表现如何？\n· 收益排名前五的因子有哪些？\n' +
  '也可以直接问某个具体因子的名称，例如「夏普比率」。'

/**
 * 内置问答入口：按关键词匹配知识库，能查数据的就查真实数据作答。
 * @param {string} text 用户问题
 * @returns {Promise<string>} 回答文本
 */
export async function answer(text) {
  const q = String(text || '').trim()
  if (!q) return '请输入一个问题。'
  let factors = []
  try { factors = await loadFactors() } catch { /* 因子库不可用时仍走静态知识 */ }
  for (const entry of KNOWLEDGE) {
    if (entry.keys.some(k => q.toLowerCase().includes(k.toLowerCase()))) {
      try {
        const result = entry.answer(factors)
        return await (result && result.then ? result : Promise.resolve(result))
      } catch { /* 数据查询失败则继续匹配下一条 */ }
    }
  }
  const hit = findFactor(factors, q)
  if (hit) {
    return `因子「${hit.name}」${hit.code ? '（' + hit.code + '）' : ''}：\n` +
      (hit.formula ? `计算公式：${hit.formula}\n` : '') +
      (hit.description || '该因子定义可在「基础因子管理」或「因子查询」页查看。')
  }
  return FALLBACK
}