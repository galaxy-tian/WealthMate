<template>
  <section v-if="allowed" class="research-board">
    <header>
      <h2>研究简报审核</h2>
      <span>待审核 {{ briefs.filter(x => !x.review).length }} 份</span>
      <el-button link type="primary" :loading="busy" @click="load">刷新</el-button>
      <el-button link type="primary" @click="$router.push('/fund-data')">基金数据管理</el-button>
      <el-button link type="primary" @click="$router.push('/fund-data?tab=import')">研究数据导入</el-button>
    </header>
    <p v-if="error">{{ error }}</p>
    <el-table v-else :data="briefs" max-height="280" empty-text="暂无研究员提交的简报">
      <el-table-column prop="title" label="简报标题" min-width="180" />
      <el-table-column prop="author" label="研究员" min-width="100" />
      
      <el-table-column prop="asof" label="观测截至" min-width="125" />
      <el-table-column label="状态" min-width="100"><template #default="{ row }">{{ row.review?.result || '待审核' }}</template></el-table-column>
      <el-table-column label="操作" width="90">
        <template #default="{ row }"><el-button link type="primary" @click="active=row; note=''">{{ row.review?'查看':'审核' }}</el-button></template>
      </el-table-column>
    </el-table>
    <el-dialog :model-value="!!active" title="研究简报" width="min(720px,92vw)" @close="active=undefined" append-to-body>
      <template v-if="active">
        <strong>{{ active.author }} · {{ active.title }}</strong>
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
  </section>
</template>
<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/stores/user'
import type { ApiResponse } from '@/types/common'
import http from '@/api/http'
interface Brief {
  id:string; title:string; v:number; author:string; asof:string; snapshot:string
  review?:{result:string;note:string;reviewer:string}
}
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
</script>
<style scoped>
.research-board{border-top:1px solid #dfe4ed;margin-top:22px;padding-top:14px}
.research-board header{display:flex;flex-wrap:wrap;align-items:center;gap:18px;margin-bottom:10px}
.research-board h2{margin:0;font-size:16px}
.research-board header span{margin-right:auto;color:#566580}
.brief-text{white-space:pre-wrap;overflow-wrap:anywhere;font:inherit;line-height:1.8;margin:16px 0}
</style>
