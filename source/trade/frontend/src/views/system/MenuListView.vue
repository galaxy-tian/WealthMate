<template>
  <div class="system-page">
    <SearchPanel title="菜单管理" description="维护菜单树、Vue Router 路径和前端展示字段。" :model="filters" :loading="loading" @search="loadList" @reset="handleReset">
      <el-row :gutter="16">
        <el-col :xl="8" :lg="8" :md="12" :sm="24" :xs="24">
          <el-form-item label="状态">
            <el-select v-model="filters.status" clearable placeholder="全部">
              <el-option label="启用" :value="1" />
              <el-option label="停用" :value="0" />
            </el-select>
          </el-form-item>
        </el-col>
      </el-row>
      <template #extra>
        <el-button type="primary" @click="openDialog()">新增菜单</el-button>
      </template>
    </SearchPanel>

    <DataTable :rows="rows" :loading="loading" :pagination="false">
      <template #header>
        <div class="table-title">菜单树</div>
        <div class="muted-text">树形展示，支持新增、修改和启停</div>
      </template>

      <el-table-column type="index" label="#" width="72" />
      <el-table-column label="菜单名称" min-width="180">
        <template #default="{ row }">
          <span>{{ row.menuName }}</span>
        </template>
      </el-table-column>
      <el-table-column label="编码" prop="menuCode" min-width="160" />
      <el-table-column label="路径" prop="path" min-width="180" />
      <el-table-column label="组件" prop="component" min-width="180" />
      <el-table-column label="图标" prop="icon" min-width="120" />
      <el-table-column label="排序" prop="sortNo" width="100" />
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'">{{ row.status === 1 ? '启用' : '停用' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="220">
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

    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="680px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="上级菜单">
              <el-select v-model="form.parentId" clearable placeholder="顶级菜单" style="width: 100%">
                <el-option v-for="item in menuOptions" :key="item.id" :label="item.menuName" :value="item.id" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="菜单名称" prop="menuName">
              <el-input v-model="form.menuName" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="菜单编码" prop="menuCode">
              <el-input v-model="form.menuCode" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="路由路径">
              <el-input v-model="form.path" placeholder="/system/users" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="组件路径">
              <el-input v-model="form.component" placeholder="views/system/UserListView.vue" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="图标">
              <el-input v-model="form.icon" placeholder="Menu / UserFilled" />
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
        </el-row>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveMenu">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import SearchPanel from '@/components/form/SearchPanel.vue'
import DataTable from '@/components/table/DataTable.vue'
import { createMenu, getMenuTree, updateMenu, updateMenuStatus } from '@/api/system'
import { flattenMenus } from '@/utils/menu'
import type { MenuSavePayload, SysMenu } from '@/types/system'

const loading = ref(false)
const saving = ref(false)
const dialogVisible = ref(false)
const isEdit = ref(false)
const currentId = ref<number | null>(null)
const rows = ref<SysMenu[]>([])
const menuOptions = ref<SysMenu[]>([])
const formRef = ref<FormInstance>()

const filters = reactive({
  status: undefined as number | undefined,
})

const form = reactive<MenuSavePayload>({
  parentId: null,
  menuName: '',
  menuCode: '',
  path: '',
  component: '',
  icon: '',
  sortNo: 0,
  status: 1,
})

const rules: FormRules = {
  menuName: [{ required: true, message: '请输入菜单名称', trigger: 'blur' }],
  menuCode: [{ required: true, message: '请输入菜单编码', trigger: 'blur' }],
}

const dialogTitle = computed(() => (isEdit.value ? '编辑菜单' : '新增菜单'))

function collectOptions(list: SysMenu[]) {
  return flattenMenus(list).filter((item) => item.id)
}

async function loadList() {
  loading.value = true
  try {
    const res = await getMenuTree({ status: filters.status })
    rows.value = res.data || []
    menuOptions.value = collectOptions(res.data || [])
  } finally {
    loading.value = false
  }
}

function resetForm() {
  form.parentId = null
  form.menuName = ''
  form.menuCode = ''
  form.path = ''
  form.component = ''
  form.icon = ''
  form.sortNo = 0
  form.status = 1
}

async function openDialog(id?: number) {
  isEdit.value = Boolean(id)
  currentId.value = id || null
  resetForm()
  if (id) {
    const target = flattenMenus(rows.value).find((item) => item.id === id)
    if (target) {
      Object.assign(form, {
        parentId: target.parentId || null,
        menuName: target.menuName,
        menuCode: target.menuCode,
        path: target.path || '',
        component: target.component || '',
        icon: target.icon || '',
        sortNo: target.sortNo || 0,
        status: target.status ?? 1,
      })
    }
  }
  dialogVisible.value = true
}

async function saveMenu() {
  await formRef.value?.validate()
  saving.value = true
  try {
    if (isEdit.value && currentId.value) {
      await updateMenu(currentId.value, form)
      ElMessage.success('菜单已更新')
    } else {
      await createMenu(form)
      ElMessage.success('菜单已创建')
    }
    dialogVisible.value = false
    await loadList()
  } finally {
    saving.value = false
  }
}

async function toggleStatus(row: SysMenu) {
  await ElMessageBox.confirm(`确定${row.status === 1 ? '停用' : '启用'}菜单 ${row.menuName} 吗？`, '提示', {
    type: 'warning',
  })
  await updateMenuStatus(row.id, row.status === 1 ? 0 : 1)
  ElMessage.success('状态已更新')
  await loadList()
}

function handleReset() {
  filters.status = undefined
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
