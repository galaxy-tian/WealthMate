<template>
  <div class="factor-tree-page" v-loading="loading">
    <el-card class="tree-panel" shadow="never">
      <template #header>
        <div class="card-head">
          <div>
            <strong>因子树管理</strong>
            <span>随因子发布、改名及归档自动更新</span>
          </div>
          <a href="/quant/workspace/researcher/factor-overview?manage=base">基础因子维护</a>
        </div>
      </template>
      <div class="tree-layout">
        <aside>
          <el-segmented v-model="selectedTreeId" :options="treeOptions" @change="loadNodes" />
          <el-tree
            v-if="treeNodes.length"
            class="factor-tree"
            :data="treeNodes"
            node-key="nodeId"
            :props="{ label: 'nodeName', children: 'children' }"
            default-expand-all
            highlight-current
            @node-click="selectNode"
          >
            <template #default="{ data }">
              <span class="tree-node-label">
                <el-tag size="small" :type="data.nodeType === 'FACTOR' ? 'success' : 'primary'" effect="plain">
                  {{ data.nodeType === 'FACTOR' ? '因子' : '分类' }}
                </el-tag>
                <span>{{ nodeDisplayName(data) }}</span>
              </span>
            </template>
          </el-tree>
          <EmptyState v-else description="暂无因子树节点" />
        </aside>

        <main>
          <el-card class="inner-card" shadow="never">
            <template #header>
              <div class="card-head">
                <div>
                  <strong>当前节点</strong>
                  <span>{{ selectedNode ? nodeDisplayName(selectedNode) : '请选择左侧节点' }}</span>
                </div>
                <div class="node-actions">
                  
                  
                </div>
              </div>
            </template>
            <el-descriptions class="node-descriptions" :column="3" border>
              <el-descriptions-item label="节点类型">{{ selectedNode?.nodeType === 'FACTOR' ? '因子' : '分类' }}</el-descriptions-item>
              <el-descriptions-item label="排序">{{ selectedNode?.sortNo ?? '-' }}</el-descriptions-item>
              <el-descriptions-item label="挂载因子">{{ selectedNode ? nodeDisplayName(selectedNode) : '-' }}</el-descriptions-item>
            </el-descriptions>
          </el-card>

          <DataTable :rows="attachedFactors" :total="attachedFactors.length" row-key="nodeId" :pagination="false">
            <template #header>
              <div class="card-head">
                <div>
                  <strong>已挂载因子</strong>
                  <span>当前分类节点下的因子</span>
                </div>
              </div>
            </template>
            <el-table-column label="因子名称" min-width="220">
              <template #default="{ row }">
                <div class="factor-display-cell">
                  <strong>{{ nodeDisplayName(row) }}</strong>
                </div>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="120">
              <template #default="{ row }">
                <el-button link type="danger" @click="removeMounted(row)">移除</el-button>
              </template>
            </el-table-column>
          </DataTable>

          <el-card class="inner-card" shadow="never">
            <template #header>
              <div class="card-head">
                <div>
                  <strong>搜索可用因子</strong>
                  <span>选择后挂载到当前分类节点</span>
                </div>
              </div>
            </template>
            <div class="search-line">
              <el-input v-model="factorKeyword" clearable placeholder="搜索因子名称" @keyup.enter="loadAvailableFactors" />
              <el-button type="primary" :icon="Search" @click="loadAvailableFactors">搜索</el-button>
            </div>
            <el-table :data="availableFactors" stripe>
              <el-table-column label="因子名称" min-width="240">
                <template #default="{ row }">
                  <div class="factor-display-cell">
                    <strong>{{ factorDisplayName(row) }}</strong>
                  </div>
                </template>
              </el-table-column>
              <el-table-column label="分类" width="150">
                <template #default="{ row }">{{ factorCategoryText(row.factorCategory) }}</template>
              </el-table-column>
              <el-table-column label="操作" width="120">
                <template #default="{ row }">
                  <el-button link type="primary" :disabled="!canMount" @click="mountFactor(row.factorId)">挂载</el-button>
                </template>
              </el-table-column>
            </el-table>
          </el-card>
        </main>
      </div>
    </el-card>

    <el-dialog v-model="nodeDialogVisible" :title="editingNode ? '修改节点' : '新增节点'" width="460px">
      <el-form :model="nodeForm" label-width="86px">
        <el-form-item label="父节点">
          <el-select v-model="nodeForm.parentId" clearable placeholder="一级分类">
            <el-option v-for="item in categoryNodes" :key="item.nodeId" :label="nodeDisplayName(item)" :value="item.nodeId" />
          </el-select>
        </el-form-item>
        <el-form-item label="节点名称" required>
          <el-input v-model="nodeForm.nodeName" />
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="nodeForm.sortNo" :min="0" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="nodeDialogVisible = false">取消</el-button>
        <el-button type="primary" @click="saveNode">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { collectPages } from '@/utils/searchPages'
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Search } from '@element-plus/icons-vue'
import DataTable from '@/components/table/DataTable.vue'
import EmptyState from '@/components/common/EmptyState.vue'
import {
  createFactorTreeNode,
  deleteFactorTreeNode,
  getFactorTreeNodes,
  getFactorTrees,
  getFactors,
  mountFactorsToNode,
  removeFactorFromNode,
  updateFactorTreeNode,
} from '@/api/factor'
import { cleanText, factorCategoryText } from '@/utils/format'
import type { Factor, FactorTree, FactorTreeNode } from '@/types/operation'

const loading = ref(false)
const trees = ref<FactorTree[]>([])
const treeNodes = ref<FactorTreeNode[]>([])
const selectedTreeId = ref<number>()
const selectedNode = ref<FactorTreeNode | null>(null)
const availableFactors = ref<Factor[]>([])
const factorKeyword = ref('')
const nodeDialogVisible = ref(false)
const editingNode = ref<FactorTreeNode | null>(null)
const nodeForm = reactive({ parentId: undefined as number | undefined, nodeName: '', sortNo: 0 })

interface FactorDisplaySource {
  factorName?: string | null
  factorCode?: string | null
  nodeName?: string | null
  nodeType?: string | null
}

const treeOptions = computed(() => trees.value.map((item) => ({ label: item.treeName || '-', value: item.treeId })))
const categoryNodes = computed(() => flattenNodes(treeNodes.value).filter((item) => item.nodeType !== 'FACTOR'))
const attachedFactors = computed(() => (selectedNode.value?.children || []).filter((item) => item.nodeType === 'FACTOR'))
const canMount = computed(() => Boolean(selectedNode.value && selectedNode.value.nodeType !== 'FACTOR'))

const factorCodeDisplayMap: Record<string, string> = {
  DRAWDOWN_RECOVERY_DAYS: '回撤修复天数',
  RETURN_STABILITY: '收益稳定性',
  NAV_HIGH_RATIO: '净值创新高比例',
  POSITIVE_RETURN_MONTHS: '连续正收益月份',
  MANAGER_CHANGE_COUNT: '基金经理变更次数',
  MANAGER_TENURE: '基金经理任职年限',
  TURNOVER_RATE: '换手率',
  INDUSTRY_CONCENTRATION: '行业集中度',
  TOP10_HOLD_CONCENTRATION: '前十大持仓集中度',
  CASH_RATIO: '现金比例',
  BOND_POSITION: '债券仓位',
  STOCK_POSITION: '股票仓位',
}

function flattenNodes(nodes: FactorTreeNode[]): FactorTreeNode[] {
  return nodes.flatMap((node) => [node, ...flattenNodes(node.children || [])])
}

function selectNode(node: FactorTreeNode) {
  selectedNode.value = node
}

function isInternalCode(value?: string | null) {
  return /^[A-Z][A-Z0-9_]{2,}$/.test(String(value || ''))
}

function factorDisplayName(row: FactorDisplaySource) {
  const name = cleanText(row.factorName)
  if (name && !isInternalCode(name)) return name
  const code = String(row.factorCode || row.nodeName || '').toUpperCase()
  return factorCodeDisplayMap[code] || (isInternalCode(row.nodeName) ? '未命名因子' : cleanText(row.nodeName)) || '未命名因子'
}

function nodeDisplayName(row: FactorDisplaySource) {
  if (row.nodeType === 'FACTOR') return factorDisplayName(row)
  const name = cleanText(row.nodeName)
  return name && !isInternalCode(name) ? name : '未命名分类'
}

function openCreateNode() {
  editingNode.value = null
  nodeForm.parentId = selectedNode.value?.nodeType === 'FACTOR' ? selectedNode.value.parentId || undefined : selectedNode.value?.nodeId
  nodeForm.nodeName = ''
  nodeForm.sortNo = 0
  nodeDialogVisible.value = true
}

function openRenameNode() {
  if (!selectedNode.value) return
  editingNode.value = selectedNode.value
  nodeForm.parentId = selectedNode.value.parentId || undefined
  nodeForm.nodeName = nodeDisplayName(selectedNode.value)
  nodeForm.sortNo = selectedNode.value.sortNo || 0
  nodeDialogVisible.value = true
}

async function saveNode() {
  if (!nodeForm.nodeName.trim()) {
    ElMessage.warning('请填写节点名称')
    return
  }
  if (editingNode.value) {
    await updateFactorTreeNode(editingNode.value.nodeId, {
      parentId: nodeForm.parentId,
      nodeName: nodeForm.nodeName,
      sortNo: nodeForm.sortNo,
    })
    ElMessage.success('节点已更新')
  } else if (selectedTreeId.value) {
    await createFactorTreeNode(selectedTreeId.value, {
      parentId: nodeForm.parentId,
      nodeName: nodeForm.nodeName,
      nodeType: 'CATEGORY',
      sortNo: nodeForm.sortNo,
    })
    ElMessage.success('节点已新增')
  }
  nodeDialogVisible.value = false
  await loadNodes()
}

async function deleteSelectedNode() {
  if (!selectedNode.value) return
  await ElMessageBox.confirm('确认删除当前节点？包含子节点时将一并删除。', '删除确认', { type: 'warning' })
  await deleteFactorTreeNode(selectedNode.value.nodeId, true)
  ElMessage.success('节点已删除')
  selectedNode.value = null
  await loadNodes()
}

async function mountFactor(factorId: number) {
  if (!selectedNode.value) return
  await mountFactorsToNode(selectedNode.value.nodeId, { factorId })
  ElMessage.success('因子已挂载')
  await loadNodes()
  selectedNode.value = flattenNodes(treeNodes.value).find((item) => item.nodeId === selectedNode.value?.nodeId) || null
}

async function removeMounted(row: FactorTreeNode) {
  if (!selectedNode.value || !row.factorId) return
  await removeFactorFromNode(selectedNode.value.nodeId, row.factorId)
  ElMessage.success('因子已移除')
  await loadNodes()
  selectedNode.value = flattenNodes(treeNodes.value).find((item) => item.nodeId === selectedNode.value?.nodeId) || null
}

async function loadTrees() {
  const res = await getFactorTrees({ status: 'ACTIVE', pageNo: 1, pageSize: 20 })
  trees.value = res.data?.records || []
  selectedTreeId.value = selectedTreeId.value || trees.value[0]?.treeId
}

async function loadNodes() {
  if (!selectedTreeId.value) return
  const res = await getFactorTreeNodes(selectedTreeId.value)
  treeNodes.value = res.data || []
  if (!selectedNode.value) {
    selectedNode.value = flattenNodes(treeNodes.value).find((item) => item.nodeType !== 'FACTOR') || null
  }
}

async function loadAvailableFactors() {
  const keyword = factorKeyword.value.trim() || undefined
  availableFactors.value = await collectPages(pageNo => getFactors({keyword, factorType:'BASIC', pageNo, pageSize:100}))
}

onMounted(async () => {
  loading.value = true
  try {
    await loadTrees()
    await Promise.all([loadNodes(), loadAvailableFactors()])
  } finally {
    loading.value = false
  }
})
</script>

<style scoped>
.factor-tree-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.tree-panel,
.inner-card,
.factor-tree-page :deep(.panel-card) {
  border: 1px solid #e5edf6;
  border-radius: 8px;
}

.card-head {
  width: 100%;
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
}

.card-head strong,
.card-head span {
  display: block;
}

.card-head span {
  margin-top: 4px;
  color: #64748b;
  font-size: 13px;
}

.tree-layout {
  display: grid;
  grid-template-columns: minmax(320px, 0.35fr) minmax(0, 1fr);
  gap: 16px;
  align-items: start;
}

aside {
  display: flex;
  flex-direction: column;
  gap: 16px;
  min-width: 0;
}

main {
  display: flex;
  flex-direction: column;
  gap: 16px;
  min-width: 0;
}

.factor-tree {
  padding: 12px;
  border: 1px solid #edf2f8;
  border-radius: 8px;
}

.tree-node-label {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

.node-actions,
.search-line {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}

.search-line {
  margin-bottom: 12px;
}

.factor-tree-page :deep(.el-segmented) {
  max-width: 100%;
  overflow-x: auto;
}

.node-descriptions {
  min-width: 0;
}

.factor-display-cell {
  display: flex;
  min-width: 0;
  flex-direction: column;
  gap: 4px;
}

.factor-display-cell strong {
  overflow: hidden;
  color: #211d32;
  text-overflow: ellipsis;
  white-space: nowrap;
}

@media (max-width: 1100px) {
  .tree-layout {
    grid-template-columns: 1fr;
  }
}
</style>
