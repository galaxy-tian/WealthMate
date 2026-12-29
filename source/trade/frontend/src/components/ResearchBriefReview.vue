<template>
  <section v-if="allowed" class="research-board">
    <header>
      <h2>研究简报审核</h2>
      <span>待审核 {{ briefs.filter(x => !x.review).length }} 份</span>
      <el-button link type="primary" :loading="busy" @click="load">刷新</el-button>
      <el-button link type="primary" @click="importing = true">研究数据导入</el-button>
    </header>
    <p v-if="error">{{ error }}</p>
    <el-table v-else :data="briefs" max-height="280" empty-text="暂无研究员提交的简报">
      <el-table-column prop="title" label="简报标题" min-width="180" />
      <el-table-column prop="author" label="研究员" min-width="100" />
      <el-table-column label="版本" width="80"><template #default="{ row }">V{{ row.v }}</template></el-table-column>
      <el-table-column prop="asof" label="观测截至" min-width="125" />
      <el-table-column label="状态" min-width="100"><template #default="{ row }">{{ row.review?.result || '待审核' }}</template></el-table-column>
      <el-table-column label="操作" width="90">
        <template #default="{ row }"><el-button link type="primary" @click="active=row; note=''">{{ row.review?'查看':'审核' }}</el-button></template>
      </el-table-column>
    </el-table>
    <el-dialog :model-value="!!active" title="研究简报" width="min(720px,92vw)" @close="active=undefined" append-to-body>
      <template v-if="active">
        <strong>{{ active.author }} · {{ active.title }} V{{ active.v }}</strong>
        <pre class="brief-text">{{ active.snapshot }}</pre>
        <p v-if="active.review">{{ active.review.reviewer }} · {{ active.review.result }}　{{ active.review.note }}</p>
        <template v-else>
          <el-input v-model="note" type="textarea" maxlength="160" placeholder="审核意见，至少两个字" />
          <div style="margin-top:16px;text-align:right">
            <el-button :disabled="busy || note.trim().length < 2" @click="review('需修订')">退回修订</el-button>
            <el-button type="primary" :disabled="busy || note.trim().length < 2" @click="review('验收通过')">验收通过</el-button>
          </div>
        </template>
      </template>
    </el-dialog>
    <el-dialog v-model="importing" title="研究数据导入" width="min(760px,92vw)" append-to-body>
      <el-form label-position="top">
        <el-form-item label="数据类型">
          <el-select v-model="kind" @change="csv='';receipt=''">
            <el-option v-for="(v,k) in schemas" :key="k" :label="v.name" :value="k" />
          </el-select>
        </el-form-item>
        <el-form-item label="来源或批次说明"><el-input v-model="source" placeholder="填写数据提供方或来源说明" maxlength="120" /></el-form-item>
        <el-form-item :label="'按顺序填写，每行一条，使用英文逗号或制表符分隔，不含表头。日期格式 YYYY-MM-DD'">
          <strong>{{ schemas[kind].fields }}</strong>
          <el-input v-model="csv" type="textarea" :rows="6" placeholder="可从表格直接粘贴，字段内有逗号时请使用制表符" />
        </el-form-item>
        <p>{{ schemas[kind].notice }}</p>
        <p v-if="receipt" role="status">{{ receipt }}</p>
      </el-form>
      <template #footer>
        <el-button @click="importing=false">关闭</el-button>
        <el-button type="primary" :disabled="busy || !csv.trim() || !source.trim()" @click="upload">确认导入</el-button>
      </template>
    </el-dialog>
  </section>
</template>
<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useUserStore } from '@/stores/user'
import type { ApiResponse } from '@/types/common'
import http from '@/api/http'
interface Brief {
  id:string; title:string; v:number; author:string; asof:string; snapshot:string
  review?:{result:string;note:string;reviewer:string}
}
const schemas = {
  NAV:{name:'基金净值',fields:'基金代码、日期、单位净值、日涨幅（%）',notice:'相同基金及日期更新净值与涨幅。完成后按业务日重新计算相关因子和估值。'},
  INDEX:{name:'指数日线',fields:'指数代码、日期、指数名称、收盘点位、成交额（亿元）',notice:'相同指数及日期更新整行数据。至少两个交易日才能绘制走势。'},
  HOLDING:{name:'基金持仓',fields:'基金代码、报告日、证券代码、证券名称、类型、占比（%）、市值（元）',notice:'按基金及报告日替换该期全部持仓，请一次提供完整清单。'},
  INDUSTRY:{name:'行业配置',fields:'基金代码、报告日、行业名称、占比（%）',notice:'按基金及报告日替换该期全部行业配置。'},
  ANNOUNCEMENT:{name:'基金公告',fields:'基金代码、发布日期、标题、正文',notice:'同基金、同日且同标题的公告将更新正文。'}
}
const kind=ref<keyof typeof schemas>('NAV'), source=ref(''), csv=ref(''),receipt=ref('')
const store=useUserStore()
const allowed=computed(()=>store.roles.some(r=>['ADMIN','SUPER_ADMIN'].includes(r)))
const busy=ref(false), importing=ref(false), note=ref(''), error=ref('')
const briefs=ref<Brief[]>([]), active=ref<Brief>()
const url='/api/research-activity'
async function load(){
  if(!allowed.value)return
  busy.value=true
  try{
    const r=await http.get<unknown,ApiResponse<Brief[]>>(url+'/review')
    briefs.value=r.data.reverse().sort((a,b)=>Number(!!a.review)-Number(!!b.review))
    error.value=''
  } catch {error.value='简报加载失败，请刷新重试。'} finally {busy.value=false}
}
watch(allowed, enabled=>{ if(enabled)void load(); else briefs.value=[] },{immediate:true})
async function review(result:string){
  if(!active.value || busy.value)return
  busy.value=true
  try{
    await http.post(url+'/review/'+active.value.id,{result,note:note.value.trim()})
    active.value=undefined
    await load()
    ElMessage.success('已将审核结果发回研究员')
  }catch {await load()}finally{busy.value=false}
}
async function upload(){
  if(busy.value)return
  const rows=csv.value.trim().split(/\r?\n/).filter(s=>s.trim()).map(s=>s.split(s.includes('\t')?'\t':',').map(c=>c.trim()))
  if(rows.length>2000)return ElMessage.warning('每批最多 2,000 条')
  const cfg=schemas[kind.value]
  if(!await ElMessageBox.confirm('即将导入 '+rows.length+' 条'+cfg.name+'。'+cfg.notice,'核对导入范围').then(()=>true,()=>false))return
  busy.value=true
  receipt.value=''
  try{
    const r=await http.post<unknown,ApiResponse<{batchNo:string;rowCount:number}>>(url+'/import',{kind:kind.value,source:source.value.trim(),rows})
    receipt.value='已导入 '+r.data.rowCount+' 条，批次 '+r.data.batchNo
    csv.value=''
  }catch {receipt.value='导入失败，未写入本批数据。'} finally{busy.value=false}
}
</script>
<style scoped>
.research-board{border-top:1px solid #dfe4ed;margin-top:22px;padding-top:14px}
.research-board header{display:flex;align-items:center;gap:18px;flex-wrap:wrap;margin-bottom:10px}
.research-board h2{margin:0;font-size:16px}
.research-board header span{margin-right:auto;color:#566580}
.brief-text{white-space:pre-wrap;overflow-wrap:anywhere;font:inherit;line-height:1.8;margin:16px 0}
</style>
