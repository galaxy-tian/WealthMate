<template>
  <div class="system-page">
    <SearchPanel title="字典管理" description="维护风险等级、订单状态、费用类型等字典项。" :model="filters" :loading="loading" @search="handleSearch" @reset="handleReset">
      <el-row :gutter="16">
        <el-col :xl="6" :lg="8" :md="12" :sm="24" :xs="24">
          <el-form-item label="字典类型">
            <el-input v-model="filters.dictType" placeholder="如 risk_level" clearable />
          </el-form-item>
        </el-col>
        <el-col :xl="6" :lg="8" :md="12" :sm="24" :xs="24">
          <el-form-item label="关键词">
            <el-input v-model="filters.keyword" placeholder="标签 / 值" clearable />
          </el-form-item>
        </el-col>
        <el-col :xl="6" :lg="8" :md="12" :sm="24" :xs="24">
          <el-form-item label="状态">
            <el-select v-model="filters.status" clearable placeholder="全部">
              <el-option label="启用" :value="1" />
              <el-option label="停用" :value="0" />
            </el-select>
          </el-form-item>
        </el-col>
      </el-row>
      <template #extra>
        <el-button type="primary" @click="openDialog()">新增字典</el-button>
      </template>
    </SearchPanel>

    <DataTable
      :rows="rows"
      :total="total"
      v-model:page-no="filters.pageNo"
      v-model:page-size="filters.pageSize"
      :loading="loading"
      @update:page-no="loadList"
      @update:page-size="loadList"
    >
      <template #header>
        <div class="table-title">字典列表</div>
        <div class="muted-text">支持按字典类型分组维护</div>
      </template>

      <el-table-column label="ID" prop="id" width="80" />
      <el-table-column label="字典类型" prop="dictType" min-width="160" />
      <el-table-column label="字典标签" prop="dictLabel" min-width="160" />
      <el-table-column label="字典值" prop="dictValue" min-width="160" />
      <el-table-column label="排序" prop="sortNo" width="100" />
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'">{{ row.status === 1 ? '启用' : '停用' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="备注" prop="remark" min-width="180" show-overflow-tooltip />
      <el-table-column label="操作" width="200">
        <template #default="{ row }">
          <el-space wrap>
            <el-button link type="primary" @click="openDialog(row.id)">编辑</el-button>
            <el-button link :type="row.status === 1 ? 'warning' : 'success'" @click="toggleStatus(row)">
              {{ row.status === 1 ? '停用' : '启用' }}
            </el-button>
          </el-space>
        </template>
      </el-table-column>
    </DataTable>

    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="640px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="字典类型" prop="dictType">
              <el-input v-model="form.dictType" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="字典标签" prop="dictLabel">
              <el-input v-model="form.dictLabel" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="字典值" prop="dictValue">
              <el-input v-model="form.dictValue" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="排序">
              <el-input-number v-model="form.sortNo" :min="0" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="状态">
              <el-select v-model="form.status">
                <el-option label="启用" :value="1" />
                <el-option label="停用" :value="0" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="备注">
              <el-input v-model="form.remark" type="textarea" :rows="3" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveDict">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import SearchPanel from '@/components/form/SearchPanel.vue'
import DataTable from '@/components/table/DataTable.vue'
import { createDict, getDicts, updateDict, updateDictStatus } from '@/api/system'
import type { DictQuery, DictSavePayload, SysDict } from '@/types/system'

const loading = ref(false)
const saving = ref(false)
const dialogVisible = ref(false)
const isEdit = ref(false)
const currentId = ref<number | null>(null)
const rows = ref<SysDict[]>([])
const total = ref(0)
const formRef = ref<FormInstance>()

const filters = reactive<DictQuery>({
  dictType: '',
  keyword: '',
  status: undefined,
  pageNo: 1,
  pageSize: 10,
})

const form = reactive<DictSavePayload>({
  dictType: '',
  dictLabel: '',
  dictValue: '',
  sortNo: 0,
  status: 1,
  remark: '',
})

const rules: FormRules = {
  dictType: [{ required: true, message: '请输入字典类型', trigger: 'blur' }],
  dictLabel: [{ required: true, message: '请输入字典标签', trigger: 'blur' }],
  dictValue: [{ required: true, message: '请输入字典值', trigger: 'blur' }],
}

const dialogTitle = computed(() => (isEdit.value ? '编辑字典' : '新增字典'))

async function loadList() {
  loading.value = true
  try {
    const res = await getDicts({
      dictType: filters.dictType || undefined,
      keyword: filters.keyword || undefined,
      status: filters.status,
      pageNo: filters.pageNo,
      pageSize: filters.pageSize,
    })
    rows.value = res.data?.records || []
    total.value = res.data?.total || 0
  } finally {
    loading.value = false
  }
}

function resetForm() {
  form.dictType = ''
  form.dictLabel = ''
  form.dictValue = ''
  form.sortNo = 0
  form.status = 1
  form.remark = ''
}

async function openDialog(id?: number) {
  isEdit.value = Boolean(id)
  currentId.value = id || null
  resetForm()
  if (id) {
    const target = rows.value.find((item) => item.id === id)
    if (target) {
      Object.assign(form, {
        dictType: target.dictType,
        dictLabel: target.dictLabel,
        dictValue: target.dictValue,
        sortNo: target.sortNo || 0,
        status: target.status ?? 1,
        remark: target.remark || '',
      })
    }
  }
  dialogVisible.value = true
}

async function saveDict() {
  await formRef.value?.validate()
  saving.value = true
  try {
    if (isEdit.value && currentId.value) {
      await updateDict(currentId.value, form)
      ElMessage.success('字典已更新')
    } else {
      await createDict(form)
      ElMessage.success('字典已创建')
    }
    dialogVisible.value = false
    await loadList()
  } finally {
    saving.value = false
  }
}

async function toggleStatus(row: SysDict) {
  await ElMessageBox.confirm(`确定${row.status === 1 ? '停用' : '启用'}字典 ${row.dictLabel} 吗？`, '提示', {
    type: 'warning',
  })
  await updateDictStatus(row.id, row.status === 1 ? 0 : 1)
  ElMessage.success('状态已更新')
  await loadList()
}

function handleSearch() {
  filters.pageNo = 1
  loadList()
}

function handleReset() {
  filters.dictType = ''
  filters.keyword = ''
  filters.status = undefined
  filters.pageNo = 1
  filters.pageSize = 10
  loadList()
}

onMounted(loadList)
</script>

<style scoped>
.system-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.table-title {
  font-size: 16px;
  font-weight: 700;
  color: #10243e;
}
</style>
