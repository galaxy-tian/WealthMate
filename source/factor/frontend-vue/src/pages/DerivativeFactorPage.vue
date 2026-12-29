<template>
  <section class="panel factor-manage-page">
    <div class="panel-head">
      <h2>衍生因子管理</h2>
      <small>共 {{ factors.length }} 个衍生因子</small>
      <el-button type="primary" aria-label="创建衍生因子" @click="openCreate">创建衍生因子</el-button>
    </div>

    <el-table :data="factors" v-loading="loading" style="width:100%" empty-text="暂无衍生因子">
      <el-table-column type="index" label="#" width="50" />
      <el-table-column prop="name" label="名称" min-width="140" />
      <el-table-column prop="formula" label="公式" min-width="260" show-overflow-tooltip>
        <template #default="{ row }">
          <code>{{ row.formula || '—' }}</code>
        </template>
      </el-table-column>
      <el-table-column prop="description" label="说明" min-width="160" show-overflow-tooltip />
      <el-table-column prop="createdAt" label="创建时间" width="160">
        <template #default="{ row }">{{ row.createdAt?.substring(0, 16) }}</template>
      </el-table-column>
      <el-table-column label="状态" width="70">
        <template #default="{ row }">
          <el-tag :type="row.enabled ? 'success' : 'info'" size="small">{{ row.enabled ? '启用' : '停用' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="182" fixed="right">
        <template #default="{ row }">
          <el-button type="primary" link :disabled="!row.editable" @click="openEdit(row)">编辑</el-button>
          <el-button type="primary" link @click="togglePin(row)">{{ row.pinned?'取消置顶':'置顶' }}</el-button>
          <el-button type="danger" link :disabled="!row.editable" @click="handleDelete(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <!-- 创建/编辑 弹窗 -->
    <el-dialog v-model="dialog.visible" :title="dialog.isEdit ? '编辑衍生因子' : '创建衍生因子'" width="800px" destroy-on-close>
      <el-form :model="dialog.form" label-width="100px">
        <el-form-item label="因子名称">
          <el-input v-model="dialog.form.name" placeholder="如：5日动量因子" />
        </el-form-item>
        <el-form-item label="因子编码">
          <el-input v-model="dialog.form.code" placeholder="英文编码如 mom_5" :disabled="dialog.isEdit" />
        </el-form-item>

        <el-form-item label="计算方法">原值按所选权重相加，仅使用成分完整的基金与日期。</el-form-item>
        <el-form-item label="因子说明"><el-input v-model="dialog.form.description" type="textarea" /></el-form-item>
        <el-form-item label="权重组合" v-if="dialog.weightRows.length">
          <el-table :data="dialog.weightRows" border size="small" max-height="200">
            <el-table-column prop="name" label="因子名称" />
            <el-table-column label="权重(%)" width="150">
              <template #default="{ row }">
                <el-input-number v-model="row.weight" :min="0" :max="100" :step="5" size="small" />
              </template>
            </el-table-column>
          </el-table>
          <div style="margin-top:8px;font-size:12px;color:#909399;">
            权重和: {{ weightSum }}%{{ weightSum !== 100 ? '（需=100%）' : ' ✓' }}
          </div>
        </el-form-item>

        <el-form-item label="关联因子">
          <el-select v-model="dialog.selectedBaseIds" multiple filterable placeholder="选择基础因子（权重组合用）" style="width:100%">
            <el-option v-for="f in allBaseFactors" :key="f.id" :label="f.label" :value="f.id" />
          </el-select>
        </el-form-item>
      </el-form>
      <WeightedPreview kind="derived" :parts="dialog.weightRows" :valid="weightSum===100"/>

      <template #footer>
        <el-button @click="dialog.visible = false">取消</el-button>
        <el-button type="primary" :loading="dialog.saving" @click="submitDialog" :disabled="!dialog.form.name || weightSum!==100">
          {{ dialog.isEdit ? '保存' : '创建' }}
        </el-button>
      </template>
    </el-dialog>
  </section>
</template>

<script setup>
import WeightedPreview from '../components/WeightedPreview.vue'
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  getDerivativeFactors, getBaseFactors,
  createDerivativeFactor, updateDerivativeFactor, deleteDerivativeFactor
} from '../api'

import {getFactorWorkspace,pinDerivativeFactor} from '../api'
function error(e){ElMessage.error(e.response?.data?.message||e.message||'操作失败')}
async function togglePin(row){
  try{await pinDerivativeFactor(row.id,!row.pinned);await load()}catch(e){error(e)}
}
const loading = ref(false)
const factors = ref([])
const allBaseFactors = ref([])
const dialog = reactive({
  visible: false, isEdit: false, saving: false,
  form: { name: '', code: '', description: '', formula: '' },
  selectedBaseIds: [],
  weightRows: []
})

const weightSum = computed(() => Number(dialog.weightRows.reduce((s,r)=>s+Number(r.weight||0),0).toFixed(8)))

async function load() {
  loading.value = true
  try {
    const [f, bf, meta] = await Promise.all([
      getDerivativeFactors(),
      getBaseFactors({ size: 10000 }), getFactorWorkspace()
    ])
    factors.value = (Array.isArray(f)?f:[]).map(item=>({
      ...item,...meta.factors.find(m=>m.id===String(item.id)),
      parts:meta.components.filter(c=>c.parent===String(item.id))
    })).sort((a,b)=>Number(b.pinned)-Number(a.pinned))
    const items = bf?.items || bf || []
    allBaseFactors.value = items.filter(i=>i.enabled&&i.derivable).map(item => ({ id: item.id, label: `${item.name} (${item.code})` }))
  } catch(e){error(e)} finally {
    loading.value = false
  }
}

function openCreate() {
  dialog.isEdit = false
  dialog.visible = true
  dialog.form = { name: '', code: '', description: '', formula: '' }
  dialog.selectedBaseIds = []
  dialog.weightRows = []
}

function openEdit(row) {
  dialog.isEdit=true
  dialog.editId=row.id
  dialog.form={name:row.name,code:row.code,description:row.description||''}
  dialog.selectedBaseIds= (row.parts||[]).map(p=>p.id)
  dialog.weightRows.forEach((r,i)=>r.weight=Number(row.parts[i].weight))
  dialog.visible=true
}

async function handleDelete(row) {
  try {
    await ElMessageBox.confirm(`确定删除「${row.name}」？`, '确认', { type: 'warning' })
    await deleteDerivativeFactor(row.id)
    ElMessage.success('已归档')
    await load()
  } catch(e){ if(e!=='cancel'&&e!=='close')error(e) }
}

// 选中关联因子时自动分配权重
watch(() => dialog.selectedBaseIds, (ids) => {
  dialog.weightRows = ids.map((id,idx) => {
    const info = allBaseFactors.value.find(i => i.id === id)
    return { id, name: info?.label || id, weight: ids.length ? (Math.floor(10000 / ids.length) + (idx < 10000 % ids.length ? 1 : 0))/100 : 0 }
  })
}, { deep: true, flush: 'sync' })

async function submitDialog() {
  if (!dialog.form.name) return
  dialog.saving = true
  try {
    const payload = {
      name: dialog.form.name,
      code: dialog.form.code || null,
      description: dialog.form.description,
      items: dialog.weightRows.map(r => ({ baseFactorId: r.id, weight: r.weight }))
    }
    if (dialog.isEdit) {
      await updateDerivativeFactor(dialog.editId,payload)
    } else {
      await createDerivativeFactor(payload)
    }
    dialog.visible = false
    ElMessage.success(dialog.isEdit ? '已更新' : '已创建')
    await load()
  } catch (e) {
    ElMessage.error(e?.response?.data?.message || '操作失败')
  } finally {
    dialog.saving = false
  }
}

onMounted(async()=>{
  await load()
  const params=new URLSearchParams(location.search)
  if(params.has('new'))openCreate()
  if(params.has('edit')){
    const row=factors.value.find(item=>item.id===params.get('edit'))
    if(row?.editable)openEdit(row)
    else ElMessage.warning('该因子只读，可另建自定义因子')
  }
})
</script>

<style scoped>
.formula-editor { width: 100%; }
.formula-toolbar {
  display: flex; align-items: center; gap: 8px; flex-wrap: wrap;
  margin-bottom: 8px; padding: 4px 0; border-bottom: 1px solid var(--rule);
}
.toolbar-label {
  font-size: 13px; color: var(--muted); min-width: 56px; flex-shrink: 0;
}
.formula-chip {
  cursor: pointer; user-select: none; transition: all 0.15s;
}
.formula-chip:hover { text-decoration: underline; }
.formula-input { margin-top: 4px; }
.formula-hint {
  margin-top: 8px; font-size: 12px; color: var(--muted); line-height: 1.6;
}
</style>
