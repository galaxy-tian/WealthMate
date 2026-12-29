<template>
  <div class="system-page">
    <SearchPanel title="角色管理" description="维护角色、菜单授权和权限授权。" :model="filters" :loading="loading" @search="handleSearch" @reset="handleReset">
      <el-row :gutter="16">
        <el-col :xl="6" :lg="8" :md="12" :sm="24" :xs="24">
          <el-form-item label="关键词">
            <el-input v-model="filters.keyword" placeholder="角色编码 / 名称" clearable />
          </el-form-item>
        </el-col>
        <el-col :xl="6" :lg="8" :md="12" :sm="24" :xs="24">
          <el-form-item label="角色编码">
            <el-input v-model="filters.roleCode" clearable />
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
        <el-button type="primary" @click="openDialog()">新增角色</el-button>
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
        <div class="table-title">角色列表</div>
        <div class="muted-text">支持菜单授权、权限授权和状态流转</div>
      </template>

      <el-table-column label="ID" prop="id" width="80" />
      <el-table-column label="角色编码" prop="roleCode" min-width="150" />
      <el-table-column label="角色名称" prop="roleName" min-width="160" />
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'">{{ row.status === 1 ? '启用' : '停用' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="备注" prop="remark" min-width="220" show-overflow-tooltip />
      <el-table-column label="操作" width="340" fixed="right">
        <template #default="{ row }">
          <el-space wrap>
            <el-button link type="primary" @click="openDialog(row.id)">编辑</el-button>
            <el-button link type="primary" @click="openMenuDialog(row)">菜单授权</el-button>
            <el-button link type="primary" @click="openPermissionDialog(row)">权限授权</el-button>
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
            <el-form-item label="角色编码" prop="roleCode">
              <el-input v-model="form.roleCode" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="角色名称" prop="roleName">
              <el-input v-model="form.roleName" />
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
            <el-form-item label="备注">
              <el-input v-model="form.remark" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveRole">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="menuDialogVisible" title="菜单授权" width="720px" destroy-on-close>
      <el-tree
        ref="menuTreeRef"
        :data="menuTree"
        :props="{ label: 'menuName', children: 'children' }"
        node-key="id"
        show-checkbox
        default-expand-all
        :default-checked-keys="selectedMenuIds"
      />
      <template #footer>
        <el-button @click="menuDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveMenus">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="permissionDialogVisible" title="权限授权" width="720px" destroy-on-close>
      <el-scrollbar height="420px">
        <el-checkbox-group v-model="selectedPermissionIds">
          <el-space wrap>
            <el-checkbox v-for="item in permissionOptions" :key="item.id" :label="item.id">
              {{ item.permissionName }}（{{ item.permissionCode }}）
            </el-checkbox>
          </el-space>
        </el-checkbox-group>
      </el-scrollbar>
      <template #footer>
        <el-button @click="permissionDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="savePermissions">保存</el-button>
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
  assignRoleMenus,
  assignRolePermissions,
  createRole,
  getMenuTree,
  getPermissions,
  getRole,
  getRoles,
  updateRole,
  updateRoleStatus,
} from '@/api/system'
import type { SysMenu, SysPermission, SysRole, RoleQuery, RoleSavePayload } from '@/types/system'

const loading = ref(false)
const saving = ref(false)
const dialogVisible = ref(false)
const menuDialogVisible = ref(false)
const permissionDialogVisible = ref(false)
const isEdit = ref(false)
const currentId = ref<number | null>(null)
const currentRole = ref<SysRole | null>(null)
const rows = ref<SysRole[]>([])
const total = ref(0)
const menuTree = ref<SysMenu[]>([])
const permissionOptions = ref<SysPermission[]>([])
const selectedMenuIds = ref<number[]>([])
const selectedPermissionIds = ref<number[]>([])
const formRef = ref<FormInstance>()
const menuTreeRef = ref()

const filters = reactive<RoleQuery>({
  keyword: '',
  roleCode: '',
  status: undefined,
  pageNo: 1,
  pageSize: 10,
})

const form = reactive<RoleSavePayload>({
  roleCode: '',
  roleName: '',
  remark: '',
  status: 1,
})

const rules: FormRules = {
  roleCode: [{ required: true, message: '请输入角色编码', trigger: 'blur' }],
  roleName: [{ required: true, message: '请输入角色名称', trigger: 'blur' }],
}

const dialogTitle = computed(() => (isEdit.value ? '编辑角色' : '新增角色'))

async function loadList() {
  loading.value = true
  try {
    const res = await getRoles({
      keyword: filters.keyword || undefined,
      roleCode: filters.roleCode || undefined,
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

async function loadAuxiliaryData() {
  const [menuRes, permissionRes] = await Promise.all([
    getMenuTree({ status: 1 }),
    getPermissions({ pageNo: 1, pageSize: 500, status: 1 }),
  ])
  menuTree.value = menuRes.data || []
  permissionOptions.value = permissionRes.data?.records || []
}

function resetForm() {
  form.roleCode = ''
  form.roleName = ''
  form.remark = ''
  form.status = 1
}

async function openDialog(id?: number) {
  isEdit.value = Boolean(id)
  currentId.value = id || null
  resetForm()
  if (id) {
    const res = await getRole(id)
    Object.assign(form, {
      roleCode: res.data?.roleCode || '',
      roleName: res.data?.roleName || '',
      remark: res.data?.remark || '',
      status: res.data?.status ?? 1,
    })
  }
  dialogVisible.value = true
}

async function saveRole() {
  await formRef.value?.validate()
  saving.value = true
  try {
    if (isEdit.value && currentId.value) {
      await updateRole(currentId.value, form)
      ElMessage.success('角色已更新')
    } else {
      await createRole(form)
      ElMessage.success('角色已创建')
    }
    dialogVisible.value = false
    await loadList()
  } finally {
    saving.value = false
  }
}

async function toggleStatus(row: SysRole) {
  await ElMessageBox.confirm(`确定${row.status === 1 ? '停用' : '启用'}角色 ${row.roleName} 吗？`, '提示', {
    type: 'warning',
  })
  await updateRoleStatus(row.id, row.status === 1 ? 0 : 1)
  ElMessage.success('状态已更新')
  await loadList()
}

async function openMenuDialog(row: SysRole) {
  currentRole.value = row
  selectedMenuIds.value = row.menuIds || []
  menuDialogVisible.value = true
}

async function saveMenus() {
  if (!currentRole.value) return
  const checked = menuTreeRef.value?.getCheckedKeys?.() || []
  saving.value = true
  try {
    await assignRoleMenus(currentRole.value.id, checked)
    ElMessage.success('菜单授权已保存')
    menuDialogVisible.value = false
    await loadList()
  } finally {
    saving.value = false
  }
}

async function openPermissionDialog(row: SysRole) {
  currentRole.value = row
  selectedPermissionIds.value = row.permissionIds || []
  permissionDialogVisible.value = true
}

async function savePermissions() {
  if (!currentRole.value) return
  saving.value = true
  try {
    await assignRolePermissions(currentRole.value.id, selectedPermissionIds.value)
    ElMessage.success('权限授权已保存')
    permissionDialogVisible.value = false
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
  filters.roleCode = ''
  filters.status = undefined
  filters.pageNo = 1
  filters.pageSize = 10
  loadList()
}

onMounted(async () => {
  await Promise.all([loadList(), loadAuxiliaryData()])
})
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
