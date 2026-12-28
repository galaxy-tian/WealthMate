<template>
  <div class="client-flow-page" v-loading="loading">
    <div class="flow-title-row">
      <div>
        <h1>风险测评</h1>
        <p>完成问卷后，我们将为你匹配更适合的投顾组合。</p>
      </div>
      <SourceTag source="/api/customer-kyc/questions + options + assessments" />
    </div>

    <StepProcess :steps="steps" :active="activeStep" />

    <div class="flow-grid-2">
      <div class="client-flow-page">
        <el-card class="flow-card" shadow="never">
          <div class="assessment-progress">
            <div>
              <span>已完成</span>
              <strong>{{ answeredCount }} / {{ questions.length || 0 }}</strong>
              <el-progress :percentage="progress" />
            </div>
            <div>
              <span>当前预估风险等级</span>
              <strong>{{ riskLabel(estimatedRisk) }}</strong>
              <RiskLevelScale :value="estimatedRisk" />
            </div>
            <div>
              <span>结果将在提交后更新</span>
              <p>请如实填写，以获得更准确的评估结果。</p>
            </div>
          </div>
        </el-card>

        <el-card class="flow-card" shadow="never">
          <template #header>
            <div class="flow-card__header">
              <span>问卷题目</span>
              <el-tag v-if="pages.length" type="primary" effect="plain">第 {{ activeStep + 1 }} 步</el-tag>
            </div>
          </template>

          <div v-if="visibleQuestions.length" class="question-list">
            <div v-for="(question, index) in visibleQuestions" :key="question.id" class="question-block">
              <h3>{{ pageStartIndex + index + 1 }}. {{ cleanText(question.questionText) }}</h3>
              <div class="option-grid">
                <button
                  v-for="option in optionMap[question.id] || []"
                  :key="option.id"
                  class="option-card"
                  :class="{ 'is-active': answers[question.id] === option.id }"
                  @click="answers[question.id] = option.id"
                >
                  <strong>{{ cleanText(option.optionText) }}</strong>
                  <span>{{ option.score ?? 0 }} 分</span>
                </button>
              </div>
            </div>
          </div>

          <EmptyState v-else-if="!loading" description="暂时无法获取测评题目">
            <el-button @click="loadData">重新加载</el-button>
          </EmptyState>

          <div v-if="visibleQuestions.length" class="question-actions">
            <el-button size="large" :disabled="activeStep === 0" @click="activeStep--">上一步</el-button>
            <el-button size="large" plain @click="saveProgress">保存进度</el-button>
            <el-button v-if="!lastPage" size="large" :type="canSubmit ? 'default' : 'primary'" :disabled="!pageComplete" @click="activeStep++">下一步</el-button>
            <el-button v-if="lastPage || canSubmit" size="large" type="primary" :loading="submitting" :disabled="!canSubmit" @click="submitAssessment">提交测评</el-button>
          </div>
        </el-card>

        <div class="flow-alert">
          风险测评结果仅作为投顾服务参考，不构成收益承诺。请根据自身情况理性投资，市场有风险，投资需谨慎。
        </div>
      </div>

      <div class="flow-side">
        <el-card class="flow-card" shadow="never">
          <template #header><div class="flow-card__header"><span>测评说明</span></div></template>
          <p class="flow-muted">本测评通过风险偏好、投资经验、投资期限、资金规模等维度评估风险承受能力。</p>
          <div class="summary-row"><span>预计用时</span><strong>3-5 分钟</strong></div>
          <div class="summary-row"><span>题目数量</span><strong>{{ questions.length || '-' }} 题</strong></div>
          <div class="summary-row"><span>当前客户</span><strong>{{ customer.customerName || customer.id }}</strong></div>
        </el-card>

        <ChartCard title="各题得分" description="按已选答案统计" source="问卷选项" :option="dimensionOption" height="260" />

        <el-card class="flow-card" shadow="never">
          <template #header><div class="flow-card__header"><span>小贴士</span></div></template>
          <p class="flow-muted">不要为了购买某个产品而刻意选择更高风险选项，适配自己的长期投资节奏更重要。</p>
        </el-card>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { currentCustomerList } from '@/api/currentClient'
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import ChartCard from '@/components/chart/ChartCard.vue'
import EmptyState from '@/components/common/EmptyState.vue'
import RiskLevelScale from '@/components/common/RiskLevelScale.vue'
import SourceTag from '@/components/common/SourceTag.vue'
import StepProcess from '@/components/common/StepProcess.vue'
import { assessmentPages, assessmentSteps } from '@/utils/assessmentPages'
import http from '@/api/http'
import { getKycOptions, getKycQuestions, submitKycAssessment } from '@/api/kyc'
import { cleanText, toNumber } from '@/utils/format'
import { resolveCustomer, riskLabel } from '@/utils/clientFlow'
import type { Customer } from '@/types/customer'
import type { KycOption, KycQuestion } from '@/types/kyc'
import type { EChartsOption } from 'echarts'

const router = useRouter()
const loading = ref(false)
const submitting = ref(false)
const activeStep = ref(0)
const customer = ref<Customer>(resolveCustomer())
const questions = ref<KycQuestion[]>([])
const optionMap = reactive<Record<number, KycOption[]>>({})
const answers = reactive<Record<number, number>>({})

const pages = computed(() => assessmentPages(questions.value))
const steps = computed(() => pages.value.length
  ? [...assessmentSteps.slice(0, pages.value.length), '测评结果']
  : assessmentSteps)
const pageStartIndex = computed(() => pages.value[activeStep.value]?.start ?? 0)
const visibleQuestions = computed(() => pages.value[activeStep.value]?.questions ?? [])
const lastPage = computed(() => activeStep.value === pages.value.length - 1)
const pageComplete = computed(() => visibleQuestions.value.every(question => answers[question.id] != null))
const answeredCount = computed(() => questions.value.filter(question => answers[question.id] != null).length)
const progress = computed(() => (questions.value.length ? Math.round((answeredCount.value / questions.value.length) * 100) : 0))
const canSubmit = computed(() => questions.value.length > 0 && answeredCount.value === questions.value.length)

const score = computed(() => {
  return Object.entries(answers).reduce((total, [questionId, optionId]) => {
    const option = optionMap[Number(questionId)]?.find((item) => item.id === optionId)
    return total + toNumber(option?.score)
  }, 0)
})
const estimatedRisk = computed(() => {
  if (score.value < 30) return 'LOW'
  if (score.value < 70) return 'MEDIUM'
  return 'HIGH'
})

const dimensionOption = computed<EChartsOption>(() => ({
  tooltip: { trigger:'axis' },
  grid: { left:36, right:20, bottom:38 },
  xAxis:{ type:'category', data:questions.value.map((q,i)=>'第'+(i+1)+'题') },
  yAxis:{ type:'value',min:0 },
  series:[{name:'已选得分', type:'bar', barMaxWidth:20, data:questions.value.map(q=>optionMap[q.id]?.find(x=>x.id===answers[q.id])?.score??null),itemStyle:{color:'#6580ad'}}]
}))

async function loadData() {
  loading.value = true
  try {
    const [customerRes, questionRes] = await Promise.all([
      currentCustomerList().catch(() => null),
      getKycQuestions(),
    ])
    customer.value = resolveCustomer(customerRes?.data?.records)
    questions.value = questionRes.data || []
    await Promise.all(
      questions.value.map(async (question) => {
        const res = await getKycOptions(question.id)
        optionMap[question.id] = res.data || []
      }),
    )
    const draft=await http.get<unknown,{data:Record<string,number>}>('/api/client/workspace/draft')
    for(const q of questions.value) if(optionMap[q.id]?.some(o=>o.id===draft.data[q.id])) answers[q.id]=draft.data[q.id]
  } finally {
    loading.value = false
  }
}

async function saveProgress() {
  await http.put('/api/client/workspace/draft',answers)
  ElMessage.success('已保存至当前客户的测评草稿')
}

async function submitAssessment() {
  if (!canSubmit.value) {
    ElMessage.warning('请完成全部题目后再提交')
    return
  }
  submitting.value = true
  try {
    const res = await submitKycAssessment({
      customerId: customer.value.id,
      answers: questions.value.map((question) => ({ questionId: question.id, optionId: answers[question.id] })),
    })
    await router.push({ path: '/client/risk-result', query: { customerId: customer.value.id, assessmentId: res.data.id } })
  } finally {
    submitting.value = false
  }
}

onMounted(loadData)
</script>

<style scoped>
.assessment-progress {
  display: grid;
  grid-template-columns: 1fr 1.2fr 1fr;
  gap: 24px;
}

.assessment-progress span,
.assessment-progress p {
  color: #64748b;
}

.assessment-progress strong {
  display: block;
  margin: 8px 0;
  color: #211d32;
  font-size: 26px;
}

.question-list {
  display: flex;
  flex-direction: column;
  gap: 24px;
}

.question-block h3 {
  margin: 0 0 12px;
  color: #211d32;
}

.option-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 16px;
}

.question-actions {
  display: flex;
  justify-content: flex-end;
  flex-wrap: wrap;
  gap: 12px;
  margin-top: 24px;
}

.question-actions .el-button { margin-left: 0; }
.question-actions .el-button:first-child { margin-right: auto; }

@media (max-width: 1180px) {
  .assessment-progress,
  .option-grid {
    grid-template-columns: 1fr;
  }
}
</style>

