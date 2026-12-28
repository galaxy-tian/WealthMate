<template>
  <div class="system-page">
    <SearchPanel title="用户管理" :model="filters" :loading="loading" @search="handleSearch" @reset="handleReset">
      <el-row :gutter="16">
        <el-col :xl="6" :lg="8" :md="12" :sm="24" :xs="24">
          <el-form-item label="关键词">
            <el-input v-model="filters.keyword" placeholder="用户名 / 姓名" clearable />
          </el-form-item>
        </el-col>
        <el-col :xl="6" :lg="8" :md="12" :sm="24" :xs="24">
          <el-form-item label="用户名">
            <el-input v-model="filters.username" placeholder="输入用户名" clearable />
          </el-form-item>
        </el-col>
        <el-col :xl="6" :lg="8" :md="12" :sm="24" :xs="24">
          <el-form-item label="状态">
            <el-select v-model="filters.status" placeholder="全部" clearable>
              <el-option label="启用" :value="1" />
              <el-option label="停用" :value="0" />
            </el-select>
          </el-form-item>
        </el-col>
      </el-row>
      <template #extra>
        <el-button type="primary" @click="openDialog()">新增用户</el-button>
      </template>
    </SearchPanel>

    <DataTable
      table-layout="auto"
      :rows="rows"
      :total="total"
      v-model:page-no="filters.pageNo"
      v-model:page-size="filters.pageSize"
      :loading="loading"
      @update:page-no="loadList"
      @update:page-size="loadList"
    >
      <template #header>
        <div class="table-title">用户列表</div>
      </template>

      <el-table-column label="编号" prop="id" width="76" />
      <el-table-column label="用户名" prop="username" min-width="116" />
      <el-table-column label="姓名" prop="displayName" min-width="108" />
      <el-table-column label="手机号" prop="phone" min-width="140" />
      <el-table-column label="邮箱" prop="email" min-width="248" class-name="user-email" />
      <el-table-column label="角色" min-width="142">
        <template #default="{ row }">
          <el-space wrap>
            <el-tag v-for="role in row.roles || []" :key="role" size="small" effect="plain">{{ roleNames.get(role) || role }}</el-tag>
            <span v-if="!row.roles?.length" class="muted-text">-</span>
          </el-space>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'" effect="light">
            {{ row.status === 1 ? '启用' : '停用' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="创建时间" prop="createdAt" min-width="180" />
      <el-table-column label="操作" width="206" fixed="right">
        <template #default="{ row }">
          <el-space wrap>
            <el-button link type="primary" @click="openDialog(row.id)">编辑</el-button>
            <el-button link type="primary" @click="openRoleDialog(row)">分配角色</el-button>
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
            <el-form-item label="用户名" prop="username">
              <el-input v-model="form.username" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="姓名" prop="displayName">
              <el-input v-model="form.displayName" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="手机号">
              <el-input v-model="form.phone" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="邮箱">
              <el-input v-model="form.email" />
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
          <el-col :span="12">
            <el-form-item label="密码" :prop="isEdit ? '' : 'password'">
              <el-input v-model="form.password" type="password" show-password :placeholder="isEdit ? '留空则不修改' : '初始密码'" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveUser">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="roleDialogVisible" title="分配角色" width="560px" destroy-on-close>
      <el-select v-model="selectedRoleIds" multiple filterable collapse-tags collapse-tags-tooltip placeholder="选择角色" style="width: 100%">
        <el-option v-for="role in roleOptions" :key="role.id" :label="role.roleName || role.roleCode" :value="role.id" />
      </el-select>
      <template #footer>
        <el-button @click="roleDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveRoles">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import SearchPanel from '@/components/form/SearchPanel.vue'
import DataTable from '@/components/table/DataTable.vue'
import {
  assignUserRoles,
  createUser,
  getRoles,
  getUser,
  getUsers,
  updateUser,
  updateUserStatus,
} from '@/api/system'
import type { SysRole, SysUser, UserSavePayload, UserQuery } from '@/types/system'

const loading = ref(false)
const saving = ref(false)
const dialogVisible = ref(false)
const roleDialogVisible = ref(false)
const isEdit = ref(false)
const currentId = ref<number | null>(null)
const currentRoleUserId = ref<number | null>(null)
const rows = ref<SysUser[]>([])
const total = ref(0)
const roleOptions = ref<SysRole[]>([])
const roleNames = computed(() => new Map(roleOptions.value.map(role => [role.roleCode, role.roleName])))
const selectedRoleIds = ref<number[]>([])
const formRef = ref<FormInstance>()

const filters = reactive<UserQuery>({
  keyword: '',
  username: '',
  status: undefined,
  pageNo: 1,
  pageSize: 10,
})

const form = reactive<UserSavePayload>({
  username: '',
  displayName: '',
  phone: '',
  email: '',
  status: 1,
  password: '',
})

const rules: FormRules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  displayName: [{ required: true, message: '请输入姓名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }],
}

const dialogTitle = computed(() => (isEdit.value ? '编辑用户' : '新增用户'))

async function loadList() {
  loading.value = true
  try {
    const res = await getUsers({
      keyword: filters.keyword || undefined,
      username: filters.username || undefined,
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

async function loadRoleOptions() {
  const res = await getRoles({ pageNo: 1, pageSize: 200, status: 1 })
  roleOptions.value = res.data?.records || []
}

function resetForm() {
  form.username = ''
  form.displayName = ''
  form.phone = ''
  form.email = ''
  form.status = 1
  form.password = ''
}

async function openDialog(id?: number) {
  isEdit.value = Boolean(id)
  currentId.value = id || null
  resetForm()
  if (id) {
    const res = await getUser(id)
    Object.assign(form, {
      username: res.data?.username || '',
      displayName: res.data?.displayName || '',
      phone: res.data?.phone || '',
      email: res.data?.email || '',
      status: res.data?.status ?? 1,
      password: '',
    })
  }
  dialogVisible.value = true
}

async function saveUser() {
  await formRef.value?.validate()
  saving.value = true
  try {
    if (isEdit.value && currentId.value) {
      await updateUser(currentId.value, { ...form, password: form.password || undefined })
      ElMessage.success('用户已更新')
    } else {
      await createUser(form)
      ElMessage.success('用户已创建')
    }
    dialogVisible.value = false
    await loadList()
  } finally {
    saving.value = false
  }
}

async function toggleStatus(row: SysUser) {
  await ElMessageBox.confirm(`确定${row.status === 1 ? '停用' : '启用'}用户 ${row.displayName || row.username} 吗？`, '提示', {
    type: 'warning',
  })
  await updateUserStatus(row.id, row.status === 1 ? 0 : 1)
  ElMessage.success('状态已更新')
  await loadList()
}

async function openRoleDialog(row: SysUser) {
  currentRoleUserId.value = row.id
  selectedRoleIds.value = row.roleIds || []
  roleDialogVisible.value = true
}

async function saveRoles() {
  if (!currentRoleUserId.value) return
  saving.value = true
  try {
    await assignUserRoles(currentRoleUserId.value, selectedRoleIds.value)
    ElMessage.success('角色已分配')
    roleDialogVisible.value = false
    await loadList()
  } finally {
    saving.value = false
  }
}

function handleSearch() {
  filters.pageNo = 1
  loadList()
}

function handleReset() {
  filters.keyword = ''
  filters.username = ''
  filters.status = undefined
  filters.pageNo = 1
  filters.pageSize = 10
  loadList()
}

onMounted(async () => {
  await Promise.all([loadList(), loadRoleOptions()])
})
</script>

<style scoped>
.system-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.system-page :deep(.user-email .cell) {
  width: max-content;
  min-width: 248px;
  white-space: nowrap;
  word-break: normal;
}

.table-title {
  font-size: 16px;
  font-weight: 700;
  color: #10243e;
}
</style>
