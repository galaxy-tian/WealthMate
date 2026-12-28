<template>
  <el-button link type="primary" @click="show">问答记录</el-button>
  <el-drawer v-model="open" size="min(480px,96vw)" title="问答记录" append-to-body destroy-on-close>
    <div v-loading="loading">
      <template v-if="!detail">
        <p v-if="!rows.length&&!loading">暂无问答记录</p>
        <button class="history-row" v-for="row in rows" :key="row.conversationId" @click="read(row.conversationId)">
          <strong>{{ row.title }}</strong><small>{{ formatDateTimeMinute(row.updateTime) }}</small>
          <span>{{ row.lastMessageSummary }}</span>
        </button>
        <el-pagination v-if="count>10" small layout="prev, pager, next" :page-size="10" :total="count"
          :current-page="page" @current-change="load" />
      </template>
      <template v-else>
        <el-button link type="primary" @click="detail=undefined">返回列表</el-button>
        <article v-for="message in detail.messages" :key="message.messageId">
          <strong>{{ message.role==='USER'?'我':message.modelStatus==='LOCAL_ARCHIVE'?'本地规则记录':'投顾助手' }}</strong>
          <small>{{ formatDateTimeMinute(message.createTime) }}</small>
          <p>{{ message.content }}</p>
        </article>
      </template>
    </div>
  </el-drawer>
</template>
<script setup lang="ts">
import { ref } from 'vue'
import http from '@/api/http'
import type { ApiResponse,PageResult } from '@/types/common'
import { formatDateTimeMinute } from '@/utils/format'
interface Summary { conversationId:string;title:string;updateTime:string;lastMessageSummary:string }
interface Detail { messages:{messageId:string;role:string;createTime:string;content:string;modelStatus:string}[] }
const open=ref(false)
const loading=ref(false)
const rows=ref<Summary[]>([])
const count=ref(0)
const page=ref(1)
const detail=ref<Detail>()
const base='/api/client/ai/conversations'
async function load(n:number){
  loading.value=true
  try {
    const data=(await http.get<unknown,ApiResponse<PageResult<Summary>>>(base,{params:{pageNo:n,pageSize:10}})).data
    rows.value=data.records
    count.value=data.total
    page.value=n
  } finally { loading.value=false }
}
async function read(id:string){
  loading.value=true
  try {
    detail.value=(await http.get<unknown,ApiResponse<Detail>>(base+'/'+encodeURIComponent(id))).data
  } finally { loading.value=false }
}
function show(){
  rows.value=[]
  detail.value=undefined
  open.value=true
  void load(1)
}
</script>
<style scoped>
.history-row,article{display:block;width:100%;padding:14px 0;text-align:left;border:0;border-bottom:1px solid #e5e8ef;background:none;color:#1e2741;line-height:1.6;overflow-wrap:anywhere}
.history-row{cursor:pointer}
.history-row:hover{color:#5132aa}
small{margin-left:10px;color:#727991}
.history-row span{display:block;color:#646880}
p{white-space:pre-wrap;font-size:14px}
</style>
