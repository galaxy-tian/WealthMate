<template>
  <section class="panel factor-manage-page">
    <div class="panel-head">
      <h2>基础因子管理</h2>
      <small>维护基础因子定义并查看净值因子计算记录</small>
      <el-button type="primary" @click="open('base')">新增基础因子</el-button>
    </div>

    <el-tabs v-model="tab" class="base-factor-tabs" @tab-change="onTabChange">
      <el-tab-pane label="基础因子" name="base">
        <el-table :data="rows" v-loading="pending" max-height="420">
          <el-table-column prop="code" label="编码" min-width="124" />
          <el-table-column prop="name" label="名称" min-width="150" />
          <el-table-column label="状态" width="96">
            <template #default="{ row }">{{ row.enabled ? (row.asOf ? '可用' : '待计算') : '停用' }}</template>
          </el-table-column>
          <el-table-column label="数据日期" width="124">
            <template #default="{ row }">{{ row.asOf || '未计算' }}</template>
          </el-table-column>
          <el-table-column width="92">
            <template #default="{ row }">
              <el-button v-if="row.editable" link type="primary" @click="edit(row)">编辑</el-button>
              <span v-else>只读</span>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>
      <el-tab-pane label="计算记录" name="log">
        <p class="log-hint">导入净值时自动重算受影响的基金和日期。手动重算覆盖全部历史，窗口不足或指标失效时清除旧值。</p>
        <el-button type="primary" :loading="pending" @click="recompute">重算净值因子</el-button>
        <p v-if="unfinished.length" v-for="run of unfinished" :key="run.batch">
          {{ run.started }} · {{ run.actor }} · {{ run.state === 'FAILED' ? '重算失败' : '重算中' }} {{ run.detail }}
        </p>
        <el-table :data="jobs" max-height="420" empty-text="暂无维护记录">
          <el-table-column prop="code" label="因子编码" min-width="152" show-overflow-tooltip />
          <el-table-column label="操作" width="85">
            <template #default="{ row }">{{ actions[row.action] || row.action }}</template>
          </el-table-column>
          <el-table-column prop="version" label="版本" width="60" />
          <el-table-column prop="num" label="值数量" width="88" />
          <el-table-column prop="asOf" label="最新日" width="112" />
          <el-table-column prop="navBatch" label="净值批次" width="110" show-overflow-tooltip>
            <template #default="{ row }">{{ row.navBatch || '初始净值' }}</template>
          </el-table-column>
          <el-table-column prop="batch" label="任务批次" width="165" show-overflow-tooltip />
          <el-table-column prop="actor" label="操作者" width="95" />
          <el-table-column prop="created" label="时间" width="165" />
        </el-table>
      </el-tab-pane>
    </el-tabs>

    <el-dialog v-model="showForm" :title="form.id ? '编辑基础因子' : '新增基础因子'" width="520px">
      <el-form label-width="96px" :model="form">
        <el-form-item label="名称"><el-input v-model="form.name" maxlength="100" /></el-form-item>
        <el-form-item label="编码"><el-input v-model="form.code" :disabled="!!form.id" maxlength="60" placeholder="以字母开头，支持下划线和数字" /></el-form-item>
        <el-form-item label="计算方法"><el-select v-model="form.fetchLogic">
          <el-option v-for="[key, name] of methods" :key="key" :value="key" :label="name" />
        </el-select></el-form-item>
        <el-form-item label="分类"><el-select v-model="form.categoryId">
          <el-option v-for="cat in categories" :key="cat.id" :value="cat.id" :label="cat.name" />
        </el-select></el-form-item>
        <el-form-item label="说明"><el-input v-model="form.description" type="textarea" maxlength="300" /></el-form-item>
        <el-form-item label="状态"><el-switch v-model="form.enabled" active-text="启用" inactive-text="停用" /></el-form-item>
        <el-form-item label="支持衍生"><el-switch v-model="form.derivable" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showForm = false">取消</el-button>
        <el-button type="primary" :loading="pending" @click="save" :disabled="!form.code || !form.name || !form.categoryId">保存</el-button>
      </template>
    </el-dialog>
  </section>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getBaseFactors, getFactorWorkspace, getFactorCategories, saveBaseFactor, recomputeFactors } from '../api'

const actions = { PUBLISH: '发布', DISABLE: '停用', ARCHIVE: '归档', RECOMPUTE: '重算', NAV_SYNC: '净值同步' }
const methods = [['NAV', '单位净值', '元'], ['DAILY_RETURN', '当日收益率', '%'],
  ...[5, 21, 63, 126, 252].map(n => ['RET_' + n, '近' + n + '期复合收益率', '%']),
  ['VOL_252', '252 期年化波动率', '%'], ['MDD_252', '252 期最大回撤', '%'], ['SHARPE_252', '252 期夏普比率（零无风险利率）', '倍']]

const tab = ref('base')
const pending = ref(false)
const showForm = ref(false)
const form = ref({})
const rows = ref([])
const jobs = ref([])
const categories = ref([])
const unfinished = ref([])

function error(e) { ElMessage.error(e.response?.data?.message || e.message || '操作未完成') }

async function reload() {
  const [list, catalog, cats] = await Promise.all([getBaseFactors({ size: 10000 }), getFactorWorkspace(), getFactorCategories()])
  rows.value = list.items.map(item => ({ ...item, ...catalog.factors.find(f => String(f.id) === String(item.id)) }))
  jobs.value = catalog.jobs
  unfinished.value = (catalog.runs || []).filter(r => r.state !== 'SUCCESS')
  categories.value = cats
}

function open(type = 'base') {
  tab.value = type
  pending.value = true
  reload().catch(error).finally(() => { pending.value = false })
}

function onTabChange(name) {
  pending.value = true
  reload().catch(error).finally(() => { pending.value = false })
}

function edit(row) {
  form.value = row ? { ...row } : { name: '', code: '', fetchLogic: 'RET_21', enabled: true, derivable: true, categoryId: categories.value[0]?.id, description: '' }
  showForm.value = true
}

async function save() {
  if (pending.value) return
  pending.value = true
  try {
    const { name, id, code, fetchLogic, categoryId, description, enabled, derivable } = form.value
    await saveBaseFactor({ name, id, code, fetchLogic, categoryId, description, enabled, derivable, dataType: 'DECIMAL', dataSource: 'ua_nav', updateFrequency: 'DAILY', unit: methods.find(r => r[0] === fetchLogic)?.[2] })
    await reload()
    showForm.value = false
    ElMessage.success('基础因子已保存')
  } catch (e) { error(e) } finally { pending.value = false }
}

async function recompute() {
  if (pending.value) return
  try {
    await ElMessageBox.confirm('确认使用最新基金净值更新已启用的因子？', '重算净值因子')
    pending.value = true
    const result = await recomputeFactors()
    await reload()
    ElMessage.success('重算完成，净值截至 ' + result.asOf)
  } catch (e) {
    if (e !== 'cancel' && e !== 'close') { error(e); await reload().catch(error) }
  } finally { pending.value = false }
}

onMounted(() => open('base'))
</script>

<style scoped>
.base-factor-tabs { margin-top: 8px; }
.log-hint { margin: 0 0 12px; color: var(--muted); font-size: 13px; line-height: 1.7; }
</style>