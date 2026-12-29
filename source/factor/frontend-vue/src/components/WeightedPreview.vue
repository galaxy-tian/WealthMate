<template>
  <div class="weighted-preview">
    <el-button :disabled="!valid" :loading="pending" @click="preview">预览计算结果</el-button>
    <span v-if="rows.length">{{rows[0].tradeDay}} · 截面前十名</span>
    <el-table v-if="rows.length" :data="rows" max-height="200" size="small">
      <el-table-column prop="ranking" label="名次" width="64"/>
      <el-table-column prop="code" label="基金代码" width="90"/>
      <el-table-column prop="name" label="名称" min-width="150"/>
      <el-table-column prop="rawScore" label="原始值" width="130"/>
      <el-table-column prop="normalizedScore" label="同日百分位" width="110"/>
    </el-table>
  </div>
</template>
<script setup>
import {ref,watch} from 'vue'
import {ElMessage} from 'element-plus'
import {previewWeighted} from '../api'
const props=defineProps({kind:String,parts:Array,valid:Boolean})
const rows=ref([]), pending=ref(false)
let version=0
watch(()=>props.parts,()=>{rows.value=[];version++},{deep:true})
async function preview(){
  const id=version
  pending.value=true
  try {
    const response=await previewWeighted(props.kind,props.parts.map(({id,weight})=>({id,weight})))
    if(id===version)rows.value=response
  }catch(e){ElMessage.error(e.response?.data?.message||e.message)}finally{pending.value=false}
}
</script>
<style scoped>
.weighted-preview span{margin-left:14px;color:#65718a;font-size:13px}
</style>
