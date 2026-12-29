<template>
  <div class="style-factor-list">
    <el-card class="filter-card" shadow="never">
      <el-form :inline="true" :model="query">
        <el-form-item label="关键词">
          <el-input v-model="query.keyword" clearable placeholder="风格名称" />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.status" clearable placeholder="全部" style="width: 140px">
            <el-option label="已启用" value="ACTIVE" />
            <el-option label="已停用" value="INACTIVE" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="query.pageNo=1; loadData()">查询</el-button>
          <a href="/quant/workspace/researcher/style-factor?new=1">新建</a>
        </el-form-item>
      </el-form>
    </el-card>

    <DataTable
      :rows="rows"
      :total="total"
      row-key="styleFactorId"
      :page-no="query.pageNo"
      :page-size="query.pageSize"
      @update:page-no="changePage"
      @update:page-size="changeSize"
    >
      <template #header>
        <div class="table-title">
          <strong>风格因子</strong>
          <span>共 {{ total }} 个</span>
        </div>
      </template>
      <el-table-column label="风格名称" min-width="150">
        <template #default="{ row }">
          <el-button link type="primary" @click="router.push(`/style-factors/${row.styleFactorId || row.id}`)">
            {{ styleNameText(row.styleName) }}
          </el-button>
        </template>
      </el-table-column>
      <el-table-column label="风格类型" min-width="160">
        <template #default="{ row }">
          <div class="style-code-cell">
            <strong>{{ styleNameText(row.styleCode || row.styleName) }}</strong>
          </div>
        </template>
      </el-table-column>
      <el-table-column label="组成因子" min-width="210">
        <template #default="{ row }">
          <div class="factor-chips">
            <el-tag v-for="item in (row.items || []).slice(0, 3)" :key="item.itemId || item.sourceCode" effect="light">
              {{ cleanText(item.sourceName) || item.sourceCode }}
            </el-tag>
            <span v-if="(row.items || []).length > 3">等 {{ row.items.length }} 项</span>
          </div>
        </template>
      </el-table-column>
      <el-table-column label="权重" width="120">
        <template #default="{ row }">{{ formatWeight(row.items || [], row.weight) }}</template>
      </el-table-column>
      <el-table-column label="覆盖基金" width="110">
        <template #default="{ row }">{{ row.fundCount || 0 }}</template>
      </el-table-column>
      <el-table-column label="状态" width="100">
        <template #default="{ row }"><el-tag effect="light">{{ factorStatusText(row.status) }}</el-tag></template>
      </el-table-column>
      <el-table-column label="更新时间" width="150">
        <template #default="{ row }">{{ formatDateTimeMinute(row.updatedAt) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="210" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="router.push(`/style-factors/${row.styleFactorId || row.id}`)">查看</el-button>
          <a :href="'/quant/workspace/researcher/style-factor?edit='+(row.styleFactorId || row.id)">编辑</a>　
          <a href="/quant/workspace/researcher/factor-overview?manage=log">计算记录与重算</a>
        </template>
      </el-table-column>
    </DataTable>

    <el-dialog v-model="dialogVisible" :title="editingId ? '编辑风格因子' : '新建风格因子'" width="860px">
      <el-form :model="form" label-width="100px">
        <el-row :gutter="16">
          <el-col :span="8"><el-form-item label="风格编码"><el-input v-model="form.styleCode" /></el-form-item></el-col>
          <el-col :span="8"><el-form-item label="风格名称"><el-input v-model="form.styleName" /></el-form-item></el-col>
          <el-col :span="8"><el-form-item label="排序"><el-input-number v-model="form.displayOrder" :min="1" /></el-form-item></el-col>
          <el-col :span="24"><el-form-item label="说明"><el-input v-model="form.styleDesc" /></el-form-item></el-col>
        </el-row>
      </el-form>

      <el-table :data="form.items" stripe>
        <el-table-column label="来源因子" min-width="240">
          <template #default="{ row }">
            <el-select :model-value="sourceKey(row)" filterable placeholder="选择因子" @update:model-value="setSource(row, $event)">
              <el-option-group label="基础因子">
                <el-option v-for="factor in baseFactors" :key="`BASE:${factor.factorId}`" :label="`${cleanText(factor.factorName)} ${factor.factorCode}`" :value="`BASE:${factor.factorId}`" />
              </el-option-group>
              <el-option-group label="衍生因子">
                <el-option v-for="factor in derivedFactors" :key="`DERIVED:${factor.derivedFactorId}`" :label="`${cleanText(factor.factorName)} ${factor.factorCode}`" :value="`DERIVED:${factor.derivedFactorId}`" />
              </el-option-group>
            </el-select>
          </template>
        </el-table-column>
        <el-table-column label="来源类型" width="120">
          <template #default="{ row }">{{ sourceFactorTypeText(row.sourceType) }}</template>
        </el-table-column>
        <el-table-column label="方向" width="130">
          <template #default="{ row }">
            <el-select v-model="row.direction">
              <el-option label="正向" value="POSITIVE" />
              <el-option label="负向" value="NEGATIVE" />
              <el-option label="中性" value="NEUTRAL" />
            </el-select>
          </template>
        </el-table-column>
        <el-table-column label="权重" width="160">
          <template #default="{ row }"><el-input-number v-model="row.weight" :min="0" :max="100" :precision="2" /></template>
        </el-table-column>
        <el-table-column label="操作" width="80">
          <template #default="{ $index }"><el-button link type="danger" @click="form.items.splice($index, 1)">删除</el-button></template>
        </el-table-column>
      </el-table>
      <div class="dialog-actions">
        <span>权重合计：{{ formatDecimal(itemWeightTotal) }}%</span>
        <el-button @click="addItem">添加因子</el-button>
      </div>

      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :disabled="!canSave" @click="saveStyle">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import DataTable from '@/components/table/DataTable.vue'
import { calculateStyleFactor, createStyleFactor, getDerivedFactors, getFactors, getStyleFactorDetail, getStyleFactors, updateStyleFactor } from '@/api/factor'
import { formatDecimal, cleanText, factorStatusText, formatDateTimeMinute, sourceFactorTypeText, styleNameText } from '@/utils/format'
import type { DerivedFactor, Factor, StyleFactor, StyleFactorItem } from '@/types/operation'

type EditableStyleItem = StyleFactorItem & { sourceKey?: string }

const router = useRouter()
const rows = ref<StyleFactor[]>([])
const total = ref(0)
const baseFactors = ref<Factor[]>([])
const derivedFactors = ref<DerivedFactor[]>([])
const dialogVisible = ref(false)
const editingId = ref<number | null>(null)
const query = reactive({ keyword: '', status: '', pageNo: 1, pageSize: 10 })
const form = reactive<StyleFactor & { items: EditableStyleItem[] }>({
  styleCode: '',
  styleName: '',
  styleDesc: '',
  displayOrder: 10,
  status: 'ACTIVE',
  items: [],
})

const itemWeightTotal = computed(() => form.items.reduce((sum, item) => sum + Number(item.weight || 0), 0))
const canSave = computed(() => Boolean(form.styleCode && form.styleName && form.items.length >= 1 && itemWeightTotal.value > 0))

function formatWeight(items: StyleFactorItem[], fallback?: number) {
  const totalWeight = items.reduce((sum, item) => sum + Number(item.weight || 0), 0)
  return `${formatDecimal(totalWeight || Number(fallback || 0))}%`
}

function sourceKey(item: EditableStyleItem) {
  if (item.sourceKey) return item.sourceKey
  if (item.sourceType === 'DERIVED' && item.derivedFactorId) return `DERIVED:${item.derivedFactorId}`
  if ((item.sourceType === 'BASE' || !item.sourceType) && item.baseFactorId) return `BASE:${item.baseFactorId}`
  return ''
}

function setSource(item: EditableStyleItem, value: string) {
  const [sourceType, idText] = value.split(':')
  const sourceId = Number(idText)
  item.sourceType = sourceType
  item.sourceKey = value
  item.baseFactorId = sourceType === 'BASE' ? sourceId : undefined
  item.derivedFactorId = sourceType === 'DERIVED' ? sourceId : undefined
}

function resetForm() {
  editingId.value = null
  form.styleCode = ''
  form.styleName = ''
  form.styleDesc = ''
  form.displayOrder = 10
  form.status = 'ACTIVE'
  form.items = []
}

async function openDialog(row?: StyleFactor) {
  resetForm()
  if (row) {
    const id = Number(row.styleFactorId || row.id)
    const detail = (await getStyleFactorDetail(id)).data || row
    editingId.value = id
    form.styleCode = detail.styleCode || ''
    form.styleName = detail.styleName || ''
    form.styleDesc = detail.styleDesc || ''
    form.displayOrder = detail.displayOrder || 10
    form.status = detail.status || 'ACTIVE'
    form.items = (detail.items || []).map((item) => ({ ...item, sourceKey: item.sourceType === 'DERIVED' ? `DERIVED:${item.derivedFactorId}` : `BASE:${item.baseFactorId}` }))
  } else {
    addItem()
  }
  dialogVisible.value = true
}

function addItem() {
  const nextBase = baseFactors.value[form.items.length]?.factorId || baseFactors.value[0]?.factorId
  form.items.push({ sourceType: 'BASE', baseFactorId: nextBase, direction: 'POSITIVE', weight: 100 / Math.max(1, form.items.length + 1), sourceKey: nextBase ? `BASE:${nextBase}` : '' })
}

async function saveStyle() {
  const payload = {
    styleCode: form.styleCode,
    styleName: form.styleName,
    styleDesc: form.styleDesc,
    displayOrder: form.displayOrder,
    status: form.status,
    items: form.items.map((item) => {
      const { sourceKey: _sourceKey, ...rest } = item as EditableStyleItem
      return rest
    }),
  }
  if (editingId.value) {
    await updateStyleFactor(editingId.value, payload)
  } else {
    await createStyleFactor(payload)
  }
  ElMessage.success('保存完成')
  dialogVisible.value = false
  await loadData()
}


async function loadData() {
  const res = await getStyleFactors(query)
  rows.value = res.data?.records || []
  total.value = res.data?.total || 0
}

function changePage(pageNo: number) {
  query.pageNo = pageNo
  loadData()
}

function changeSize(pageSize: number) {
  query.pageSize = pageSize
  query.pageNo = 1
  loadData()
}

onMounted(async () => {
  const [baseRes, derivedRes] = await Promise.all([
    getFactors({ pageNo: 1, pageSize: 80, factorType: 'BASIC', status: 'ACTIVE' }),
    getDerivedFactors({ pageNo: 1, pageSize: 80, status: 'ACTIVE' }),
  ])
  baseFactors.value = baseRes.data?.records || []
  derivedFactors.value = derivedRes.data?.records || []
  await loadData()
})
</script>

<style scoped>
.style-factor-list {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.filter-card,
.style-factor-list :deep(.panel-card) {
  border: 1px solid #e5edf6;
  border-radius: 8px;
}

.table-title strong,
.table-title span {
  display: block;
}

.table-title span {
  margin-top: 4px;
  color: #64748b;
  font-size: 13px;
}

.factor-chips,
.dialog-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.style-code-cell {
  display: flex;
  flex-direction: column;
  gap: 4px;
  min-width: 0;
}

.style-code-cell strong {
  color: #211d32;
}

.dialog-actions {
  justify-content: flex-end;
  margin-top: 16px;
}

.dialog-actions span {
  color: #5931b5;
  font-weight: 700;
}
</style>
