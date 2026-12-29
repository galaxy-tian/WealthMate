<template>
  <div class="system-page">
    <SearchPanel title="权限管理" description="维护服务权限或按钮权限点。" :model="filters" :loading="loading" @search="handleSearch" @reset="handleReset">
      <el-row :gutter="16">
        <el-col :xl="6" :lg="8" :md="12" :sm="24" :xs="24">
          <el-form-item label="关键词">
            <el-input v-model="filters.keyword" placeholder="权限编码 / 名称" clearable />
          </el-form-item>
        </el-col>
        <el-col :xl="6" :lg="8" :md="12" :sm="24" :xs="24">
          <el-form-item label="类型">
            <el-select v-model="filters.permissionType" clearable placeholder="全部">
              <el-option label="服务" value="API" />
              <el-option label="按钮" value="BUTTON" />
            </el-select>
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
        <el-button type="primary" @click="openDialog()">新增权限</el-button>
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
        <div class="table-title">权限列表</div>
        <div class="muted-text">服务权限和按钮权限都可维护</div>
      </template>

      <el-table-column label="ID" prop="id" width="80" />
      <el-table-column label="权限编码" prop="permissionCode" min-width="160" />
      <el-table-column label="权限名称" prop="permissionName" min-width="160" />
      <el-table-column label="类型" prop="permissionType" width="120" />
      <el-table-column label="路径" prop="path" min-width="180" />
      <el-table-column label="方法" prop="requestMethod" width="110" />
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'">{{ row.status === 1 ? '启用' : '停用' }}</el-tag>
        </template>
      </el-table-column>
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
            <el-form-item label="权限编码" prop="permissionCode">
              <el-input v-model="form.permissionCode" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="权限名称" prop="permissionName">
              <el-input v-model="form.permissionName" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="权限类型" prop="permissionType">
              <el-select v-model="form.permissionType">
                <el-option label="服务" value="API" />
                <el-option label="按钮" value="BUTTON" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="请求方法">
              <el-select v-model="form.requestMethod" clearable>
                <el-option label="GET" value="GET" />
                <el-option label="POST" value="POST" />
                <el-option label="PUT" value="PUT" />
                <el-option label="DELETE" value="DELETE" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="路径">
              <el-input v-model="form.path" placeholder="请输入权限路径" />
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
        </el-row>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="savePermission">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import SearchPanel from '@/components/form/SearchPanel.vue'
import DataTable from '@/components/table/DataTable.vue'
import { createPermission, getPermissions, updatePermission, updatePermissionStatus } from '@/api/system'
import type { PermissionQuery, PermissionSavePayload, SysPermission } from '@/types/system'

const loading = ref(false)
const saving = ref(false)
const dialogVisible = ref(false)
const isEdit = ref(false)
const currentId = ref<number | null>(null)
const rows = ref<SysPermission[]>([])
const total = ref(0)
const formRef = ref<FormInstance>()

const filters = reactive<PermissionQuery>({
  keyword: '',
  permissionType: '',
  status: undefined,
  pageNo: 1,
  pageSize: 10,
})

const form = reactive<PermissionSavePayload>({
  permissionCode: '',
  permissionName: '',
  permissionType: 'API',
  path: '',
  requestMethod: 'GET',
  status: 1,
})

const rules: FormRules = {
  permissionCode: [{ required: true, message: '请输入权限编码', trigger: 'blur' }],
  permissionName: [{ required: true, message: '请输入权限名称', trigger: 'blur' }],
  permissionType: [{ required: true, message: '请选择权限类型', trigger: 'change' }],
}

const dialogTitle = computed(() => (isEdit.value ? '编辑权限' : '新增权限'))

async function loadList() {
  loading.value = true
  try {
    const res = await getPermissions({
      keyword: filters.keyword || undefined,
      permissionType: filters.permissionType || undefined,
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
  form.permissionCode = ''
  form.permissionName = ''
  form.permissionType = 'API'
  form.path = ''
  form.requestMethod = 'GET'
  form.status = 1
}

async function openDialog(id?: number) {
  isEdit.value = Boolean(id)
  currentId.value = id || null
  resetForm()
  if (id) {
    const target = rows.value.find((item) => item.id === id)
    if (target) {
      Object.assign(form, {
        permissionCode: target.permissionCode,
        permissionName: target.permissionName,
        permissionType: target.permissionType,
        path: target.path || '',
        requestMethod: target.requestMethod || 'GET',
        status: target.status ?? 1,
      })
    }
  }
  dialogVisible.value = true
}

async function savePermission() {
  await formRef.value?.validate()
  saving.value = true
  try {
    if (isEdit.value && currentId.value) {
      await updatePermission(currentId.value, form)
      ElMessage.success('权限已更新')
    } else {
      await createPermission(form)
      ElMessage.success('权限已创建')
    }
    dialogVisible.value = false
    await loadList()
  } finally {
    saving.value = false
  }
}

async function toggleStatus(row: SysPermission) {
  await ElMessageBox.confirm(`确定${row.status === 1 ? '停用' : '启用'}权限 ${row.permissionName} 吗？`, '提示', {
    type: 'warning',
  })
  await updatePermissionStatus(row.id, row.status === 1 ? 0 : 1)
  ElMessage.success('状态已更新')
  await loadList()
}

function handleSearch() {
  filters.pageNo = 1
  loadList()
}

function handleReset() {
  filters.keyword = ''
  filters.permissionType = ''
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
