<template>
  <div v-loading="loading" class="operation-page rule-editor">
    <div class="line">
      <PageBack @click="router.push('/operation/products/'+id)" />
      <h2>{{ title }} · 交易规则</h2>
      <span>当前生效 {{ active ? 'V'+activeRevision : '暂无' }}</span>
    </div>
    <div class="line tools">
      <el-button @click="load">刷新</el-button>
      <el-button :disabled="!active" @click="compare=true">版本对比</el-button>
      <template v-if="latest?.status === 'PENDING'">
        <span>V{{ latest.revision }} 待独立复核</span>
        <el-button v-if="reviewer" @click="change('reject')">退回</el-button>
        <el-button v-if="reviewer" type="primary" @click="change('publish')">复核并发布生效</el-button>
      </template>
      <template v-else>
        <el-button v-if="latest?.status==='DRAFT'" :disabled="dirty" @click="change('submit')">提交审核</el-button>
        <el-button type="primary" @click="change('draft')">保存草稿</el-button>
      </template>
    </div>
    <p>费率按百分比填写。0 表示明确免收。草稿经另一位具有复核权限的人员发布后才影响新委托。</p>
    <el-form label-position="top" :disabled="loading || latest?.status==='PENDING'">
      <h3>申购、赎回与费用</h3>
      <div class="fields">
        <el-form-item v-for="field in fields" :key="field.key" :label="field.name">
          <el-input-number v-model="form[field.key]" :min="0" :max="field.max" :precision="field.precision" :controls="false" />
        </el-form-item>
        <el-form-item label="投顾计提周期"><el-select v-model="form.cycleMonths"><el-option label="每月" :value="1" /><el-option label="每季度" :value="3" /></el-select></el-form-item>
      </div>
      <div class="fields notes">
        <el-form-item label="费用规则说明"><el-input type="textarea" v-model="form.feeRule" /></el-form-item>
        <el-form-item label="赎回说明"><el-input type="textarea" v-model="form.redeemRule" /></el-form-item>
      </div>
      <div class="line"><h3>成分基金费率</h3><el-button link type="primary" @click="form.tariffs.push({direction:'SELL',minDays:0})">新增档位</el-button></div>
      <p>未单独配置时沿用产品费率。每只基金的每个方向都需从 0 天开始，赎回可另加阶梯。</p>
      <div v-for="(b,i) in form.tariffs" :key="i" class="line">
        <el-select v-model="b.fundId" placeholder="选择成分" style="width:290px"><el-option v-for="f in funds" :key="f.id" :label="f.name" :value="f.id"/></el-select>
        <el-select v-model="b.direction" style="width:125px"><el-option label="申购" value="BUY"/><el-option label="赎回" value="SELL"/></el-select>
        持有满 <el-input-number v-model="b.minDays" :min="0" :precision="0" /> 天
        <el-input-number v-model="b.rate" :min="0" :max="100" :precision="4" /> %
        <el-button link @click="form.tariffs.splice(i,1)">移除</el-button>
      </div>
    </el-form>
    <h3>版本记录</h3>
    <el-table :data="versions" empty-text="尚无版本变更记录">
      <el-table-column label="版本"><template #default="{row}">V{{row.revision}}</template></el-table-column>
      <el-table-column label="状态"><template #default="{row}">{{ labels[row.status] }}</template></el-table-column>
      <el-table-column label="维护人" prop="author"/>
      <el-table-column label="复核人" prop="reviewer"/>
      <el-table-column label="变更时间" prop="updated" min-width="166"/>
      <el-table-column label="查看"><template #default="{row}"><el-button link type="primary" @click="view(row)">与生效版对比</el-button></template></el-table-column>
    </el-table>
    <el-dialog v-model="compare" title="版本对比" width="min(720px,96vw)" @closed="viewing=null">
      <el-table :data="diff"><el-table-column prop="name" label="字段"/><el-table-column prop="active" label="生效版"/><el-table-column prop="next" :label="viewing?'V'+viewing.revision:'当前表单'"/></el-table>
    </el-dialog>
  </div>
</template>
<script setup lang="ts">
import {computed,ref,onMounted} from 'vue'
import {useRoute,useRouter} from 'vue-router'
import {ElMessage,ElMessageBox} from 'element-plus'
import PageBack from '@/components/common/PageBack.vue'
import {useUserStore} from '@/stores/user'
import {isAdminRole} from '@/utils/workspaceAccess'
import http from '@/api/http'
import {getPortfolioProductDetail} from '@/api/portfolio'
import type {ApiResponse} from '@/types/common'
type Band={fundId?:number;direction:string;minDays:number;rate?:number}
type Rule={tariffs:Band[];cycleMonths?:number;feeRule?:string;redeemRule?:string;[key:string]:any}
type Version={revision:number;status:string;payload:string}
type Result={versions:Version[];active:Rule|null;funds:Array<{id:number;name:string}>}
const router=useRouter(),id=Number(useRoute().params.id)
const base='/api/operation/products/'+id+'/rules'
const loading=ref(false),title=ref('组合产品'),versions=ref<Version[]>([]),active=ref<Rule|null>(null),form=ref<Rule>({tariffs:[]}),funds=ref<Result['funds']>([])
const latest=computed(()=>versions.value[0]),activeRevision=computed(()=>versions.value.find(v=>v.status==='ACTIVE')?.revision??0)
const reviewer=computed(()=>isAdminRole(useUserStore().roles))
const snapshot=ref(''),dirty=computed(()=>snapshot.value!==JSON.stringify(form.value))
const labels:Record<string,string>={ACTIVE:'生效中',PENDING:'待复核',REJECTED:'已退回',DRAFT:'草稿',ARCHIVED:'已归档',SUPERSEDED:'已替换'}
const fields=[
  ...[['buyFeeRate','申购费率 (%)'],['redeemFeeRate','赎回费率 (%)'],['advisoryFeeRate','年投顾费率 (%)']].map(([key,name])=>({key,name,max:100,precision:4})),
  ...[['minBuyAmount','首次申购最低金额（元）'],['minAppendAmount','追加申购最低金额（元）'],['minRedeemAmount','最低赎回金额（元）']].map(([key,name])=>({key,name,max:1e12,precision:2})),
  ...[['lockPeriodDays','锁定天数'],['buyConfirmDays','申购确认交易日数'],['redeemConfirmDays','赎回确认交易日数']].map(([key,name])=>({key,name,max:key==='lockPeriodDays'?36500:60,precision:0}))
]
function convert(raw:Rule|null,display:boolean):Rule {
 const r:Rule=JSON.parse(JSON.stringify(raw??{tariffs:[],cycleMonths:1}))
 const scale=(v:number)=>Number((display?v*100:v/100).toFixed(6))
 for(const k of ['buyFeeRate','redeemFeeRate','advisoryFeeRate']) if(r[k]!=null)r[k]=scale(r[k])
 for(const b of r.tariffs) if(b.rate!=null)b.rate=scale(b.rate)
 return r
}
const compare=ref(false),viewing=ref<Version|null>(null)
function view(row:Version){viewing.value=row;compare.value=true}
const diff=computed(()=>{
 const next=viewing.value?convert(JSON.parse(viewing.value.payload),true):form.value
 const old=convert(active.value,true)
 return [...fields,{name:'投顾周期（月）',key:'cycleMonths'},{name:'费用说明',key:'feeRule'},{name:'赎回说明',key:'redeemRule'},{name:'成分费率 (%)',key:'tariffs'}].map(({name,key})=>({name,active:display(old[key]),next:display(next[key])}))
})
function display(v:unknown){return Array.isArray(v)?v.map(b=>(funds.value.find(f=>f.id===b.fundId)?.name||b.fundId)+' '+(b.direction==='BUY'?'申购':'赎回')+' '+b.minDays+'天 '+b.rate+'%').join('，')||'按产品':v??'—'}
function fill(data:Result){
 versions.value=data.versions;active.value=data.active;funds.value=data.funds
 const v=latest.value
 form.value=convert(v && ['DRAFT','PENDING','REJECTED'].includes(v.status)?JSON.parse(v.payload):data.active,true)
 snapshot.value=JSON.stringify(form.value)
}
async function load(){
 loading.value=true
 try{
   title.value=(await getPortfolioProductDetail(id)).data.productName
   fill((await http.get<unknown,ApiResponse<Result>>(base)).data)
 }finally{loading.value=false}
}
async function change(action:string){
 if(loading.value)return
 if(action==='draft' && fields.some(f=>form.value[f.key]==null)) return ElMessage.warning('请填写完整费用、金额和天数')
 if(action==='publish'&&!await ElMessageBox.confirm('确认已核对费率、申赎和确认规则？发布后对新委托生效。','独立复核').catch(()=>false))return
 loading.value=true
 try {
   fill((await http.post<unknown,ApiResponse<Result>>(base+'/'+action,{revision:latest.value?.revision??0,rule:convert(form.value,false)})).data)
   ElMessage.success('规则状态已更新')
 }finally{loading.value=false}
}
onMounted(load)
</script>
<style scoped>
.rule-editor{padding-bottom:36px}.line{display:flex;align-items:center;gap:16px;flex-wrap:wrap;margin-bottom:16px}
.line h2{margin:0 auto 0 0;font-size:21px}.tools{justify-content:flex-end}.fields{display:grid;grid-template-columns:repeat(auto-fit,minmax(205px,1fr));gap:0 24px}
.notes{grid-template-columns:repeat(auto-fit,minmax(275px,1fr))}.fields .el-input-number{width:100%}
h3{font-size:17px;margin:14px 0;padding:12px 0;border-top:1px solid #dbe1ee}
p{color:#51627a;font-size:14px;line-height:1.6;margin:6px 0 17px}
</style>