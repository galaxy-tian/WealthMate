<script setup lang="ts">
import { computed,ref,watch } from 'vue'
import { ElMessageBox } from 'element-plus'
import { UploadFilled } from '@element-plus/icons-vue'
import { importData,kinds,message,normalizeSheet,previewData,schemas,sources } from './fundAdmin'
import type { ImportInput,Kind,Preview,Receipt } from './fundAdmin'

const props=defineProps<{initial:Kind}>()
const emit=defineEmits<{(e:'saved'):void;(e:'history',batchNo:string):void}>()
const kind=ref(props.initial), source=ref(''),method=ref('file'),text=ref(''),hasHeader=ref(true)
const schema=computed(()=>schemas[kind.value])
const file=ref<File>(), fileInput=ref<HTMLInputElement>(),drag=ref(false)
const preview=ref<Preview>(),input=ref<ImportInput>(),receipt=ref<Receipt>(),error=ref('')
const pending=ref(''),busy=computed(()=>!!pending.value)
const failedOnly=ref(false),page=ref(1)
const results=computed(()=>preview.value?.rows.filter(r=>!failedOnly.value||r.action==='ERROR')||[])
const actions:Record<string,string>={ADD:'新增',UPDATE:'更新',REPLACE:'整期替换',ERROR:'异常'}
function clearResult(){
 preview.value=undefined;input.value=undefined;error.value='';receipt.value=undefined;page.value=1;failedOnly.value=false
}
function reset(){
 clearResult();text.value='';file.value=undefined;hasHeader.value=method.value==='file'
 if(fileInput.value)fileInput.value.value=''
}
watch([kind,method],reset,{flush:'sync'})
watch([hasHeader,text,source,file],clearResult,{flush:'sync'})
watch(failedOnly,()=>page.value=1)
function choose(f?:File){
 if(busy.value||!f)return
 file.value=f
 if(fileInput.value)fileInput.value.value=''
}
async function template(format:'xlsx'|'csv'){
 try{await (await import('./fundSheet')).downloadTemplate(schema.value.title,schema.value.columns,format)}
 catch(e){error.value=message(e)}
}
async function verify(){
 if(busy.value)return
 clearResult()
 pending.value='正在校验…'
 try{
  const adapter=sources.find(s=>s.id===method.value)!
  const table=await adapter.read(kind.value,method.value==='file'?file.value!:text.value)
  const rows=normalizeSheet(kind.value,table,hasHeader.value)
  input.value={kind:kind.value,source:source.value.trim(),rows}
  preview.value=await previewData(input.value)
  failedOnly.value=preview.value.errors>0
 }catch(e){error.value=message(e)}
 finally{pending.value=''}
}
async function confirm(){
 const report=preview.value, data=input.value
 if(busy.value||!data||!report?.token||report.errors)return
 pending.value='等待确认'
 const impact=report.replaced?'将移除所涉报告期原有的 '+report.replaced+' 行明细，再写入本批数据。请确认已包含各期完整清单。':
   report.updated?'相同标识的原记录会更新。':''
 try{
  await ElMessageBox.confirm('将写入 '+data.rows.length+' 行'+schema.value.title+'，来源为「'+data.source+'」。'+impact,'确认导入',
   {confirmButtonText:'确认写入',cancelButtonText:'返回核对',type:'warning'})
 }catch{pending.value='';return}
 try{
  pending.value='正在写入…'
  const saved=await importData(data,report.token)
  reset();source.value=''; receipt.value=saved;emit('saved')
 }catch(e){
  clearResult()
  error.value=message(e)+'。请先核对导入记录，再重新预览。'
 }finally{pending.value=''}
}
function errors(){
 const data=input.value
 if(!data||!preview.value)return
 const bad=preview.value.rows.filter(r=>r.action==='ERROR')
 import('./fundSheet').then(({downloadCsv})=>downloadCsv('异常明细',[['数据行','原因',...schema.value.columns],...bad.map(r=>[String(r.line),r.message,...data.rows[r.line-1]])]))
}
defineExpose({busy})
</script>
<template>
 <section v-if="receipt" class="fd-receipt" role="status">
  <h2>已导入 {{receipt.rowCount}} 行{{schema.title}}</h2>
  <p>批次号 {{receipt.batchNo}}</p>
  <p v-if="receipt.factorBatch">已同步计算 {{receipt.factorObservations}} 条因子观测，账户估值请在运营工作台核对。</p>
  <el-button type="primary" @click="reset">继续导入</el-button>
  <el-button @click="emit('history',receipt.batchNo)">查看本批记录</el-button>
 </section>
 <section v-else class="fd-import">
  <div class="fd-import-grid">
   <div>
    <h2>选择数据</h2>
    <el-form label-position="top" :disabled="busy" @submit.prevent>
     <el-form-item label="数据类型">
      <el-select v-model="kind" aria-label="数据类型" data-testid="kind">
       <el-option v-for="k in kinds" :key="k" :value="k" :label="schemas[k].title" />
      </el-select>
     </el-form-item>
     <el-form-item label="来源或批次说明">
      <el-input v-model="source" maxlength="120" show-word-limit placeholder="例如：基金公司季度披露" />
     </el-form-item>
    </el-form>
    <div class="fd-templates">
     <span>标准模板</span>
     <el-button link type="primary" :disabled="busy" @click="template('xlsx')">下载 Excel</el-button>
     <el-button link type="primary" :disabled="busy" @click="template('csv')">下载 CSV</el-button>
    </div>
   </div>
   <div>
    <div class="fd-line fd-input-head">
     <div class="fd-modes"><button v-for="s in sources" :key="s.id" :disabled="busy" :aria-pressed="method===s.id" @click="method=s.id">{{s.title}}</button></div>
     <el-checkbox v-model="hasHeader" :disabled="busy">首行为表头</el-checkbox>
    </div>
    <template v-if="method==='file'">
     <input ref="fileInput" type="file" accept=".csv,.tsv,.xlsx" hidden @change="choose(($event.target as HTMLInputElement).files?.[0])" />
     <button class="fd-drop" :class="{over:drag}" :disabled="busy" @click="fileInput?.click()" @dragover.prevent="drag=true" @dragleave="drag=false" @drop.prevent="drag=false;choose($event.dataTransfer?.files?.[0])">
       <el-icon :size="29"><UploadFilled/></el-icon>
       <b>{{file?.name||'选择文件或拖放到这里'}}</b>
       <span>{{file?'点击重新选择文件':'支持 .xlsx、.csv 和 .tsv，最大 10 MB。Excel 读取第一个工作表。'}}</span>
     </button>
    </template>
    <el-input v-else v-model="text" type="textarea" :disabled="busy" :rows="6" resize="vertical" placeholder="每行一条，用英文逗号或制表符分隔。可直接从 Excel 复制。" />
    <p class="fd-hint">{{schema.columns.join('、')}}</p>
    <p class="fd-hint">日期格式 YYYY-MM-DD，每批最多 2,000 行。{{schema.note}}</p>
   </div>
  </div>
  <p v-if="error" role="alert" class="fd-error">{{error}}</p>
  <div class="fd-toolbar fd-end">
    <el-button :disabled="busy" @click="reset">清空数据</el-button>
    <el-button type="primary" :loading="busy&&!preview" :disabled="busy||!source.trim()||!(method==='file'?file:text.trim())" @click="verify">{{pending&&!preview?pending:'预览并校验'}}</el-button>
  </div>
  <section v-if="preview&&input" class="fd-preview" data-testid="preview">
   <div class="fd-toolbar">
    <h2>导入预览</h2>
    <span role="status">共 {{input.rows.length}} 行　新增 {{preview.added}}　更新 {{preview.updated}}　<span :class="{'fd-error':preview.errors}">异常 {{preview.errors}}</span></span>
    <div class="fd-spacer"></div>
    <template v-if="preview.errors">
      <el-checkbox v-model="failedOnly">仅看异常</el-checkbox>
      <el-button @click="errors">下载异常明细</el-button>
    </template>
    <el-button type="primary" :disabled="preview.errors>0||!preview.token" :loading="busy" @click="confirm">确认导入</el-button>
   </div>
   <p v-if="preview.replaced" class="fd-warning">本次将整期替换 {{preview.replaced}} 行原有明细。请核对报告日与清单完整性。</p>
   <p v-if="preview.errors" role="alert" class="fd-error">尚未写入。请修正异常行后重新预览。行号从第一条数据开始。</p>
   <div class="fd-scroll">
    <table>
     <thead><tr><th>行号</th><th>操作</th><th>校验说明</th><th v-for="c in schema.columns" :key="c">{{c}}</th></tr></thead>
     <tbody><tr v-for="r in results.slice((page-1)*15,page*15)" :key="r.line">
      <td>{{r.line}}</td><td :class="r.action==='ERROR'?'fd-error':'fd-accent'">{{actions[r.action]||r.action}}</td>
      <td class="fd-wrap">{{r.message||'通过'}}</td>
      <td v-for="(v,i) in input.rows[r.line-1]" :key="i" class="fd-clip" :title="v">{{v||'—'}}</td>
     </tr></tbody>
    </table>
   </div>
   <el-pagination v-model:current-page="page" :page-size="15" layout="prev, pager, next" :pager-count="5" :total="results.length" hide-on-single-page />
  </section>
 </section>
</template>
