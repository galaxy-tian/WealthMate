<script setup lang="ts">
import {computed,ref,watch,onMounted} from 'vue'
import {useRoute,useRouter,onBeforeRouteLeave} from 'vue-router'
import {ElMessage,ElMessageBox} from 'element-plus'
import {Refresh,Plus,Search,Upload,Download} from '@element-plus/icons-vue'
import { getData,postData,schemas,kinds,kindTitle,fields,profileRow,label,previewData,importData,message } from './fundAdmin'
import type {Overview,Fund,Kind,ImportInput,Receipt,Batch} from './fundAdmin'
import FundImportPanel from './FundImportPanel.vue'
import './fundAdmin.css'

const route=useRoute(),router=useRouter()
const tabs={archive:'基金档案',import:'数据导入',quality:'质量检查',history:'导入记录',sources:'数据源'}
type Tab=keyof typeof tabs
const tab=computed<Tab>(()=>Object.hasOwnProperty.call(tabs,String(route.query.tab))?route.query.tab as Tab:'archive')
const initial=computed<Kind>(()=>kinds.includes(route.query.kind as Kind)?route.query.kind as Kind:'NAV')
const overview=ref<Overview>({funds:[],companies:[],types:[],indices:[],navDate:'',commonDate:'',factorDate:''})
const batches=ref<Batch[]>([])
const failures=ref<{id:number;createdAt:string;operator:string;actionName:string;reason:string}[]>([])
const loading=ref(false),saving=ref(false),error=ref(''),formError=ref('')
const importer=ref<InstanceType<typeof FundImportPanel>>()
const pending=computed(()=>saving.value||!!importer.value?.busy)
const active=computed(()=>overview.value.funds.filter(f=>f.status===1))
const ready=computed(()=>active.value.filter(f=>f.eligible).length)
const search=ref(''),type=ref(''),status=ref(''),page=ref(1),logPage=ref(1),issue=ref('')
const logQuery=ref(''),logType=ref(''),logDay=ref('')
const focused=ref<Fund>(),drawer=ref(false),editing=ref(false)
const draft=ref<string[]>([]),history=ref<Batch>()
const qItems=computed(()=>[
 {id:'days',name:'共同观测日',ok:(f:Fund)=>f.eligible,note:'未满足 252 个共同净值日的基金不会进入研究样本',kind:'NAV'},
 {id:'lag',name:'净值更新',ok:(f:Fund)=>!!f.navDate&&!f.lag,note:'与库内最新净值日比较，需结合各基金披露时间核对',kind:'NAV'},
 {id:'move',name:'净值波动核对',ok:(f:Fund)=>f.days>0&&!f.move,note:'有净值且库内未出现单日涨跌幅绝对值 ≥ 10%，仅作复核提示',kind:'NAV'},
 {id:'manager',name:'现任经理',ok:(f:Fund)=>!!f.managers,note:'已关联至少一名现任基金经理',kind:'FUND'},
 {id:'bench',name:'业绩基准',ok:(f:Fund)=>!!f.bench,note:'已填写业绩比较基准',kind:'FUND'},
 {id:'holding',name:'基金持仓',ok:(f:Fund)=>f.holdings>0,note:'至少有一期已导入的持仓明细',kind:'HOLDING'},
 {id:'industry',name:'行业配置',ok:(f:Fund)=>f.industries>0,note:'至少有一期已导入的行业配置',kind:'INDUSTRY'},
 {id:'notice',name:'基金公告',ok:(f:Fund)=>f.announcements>0,note:'至少有一条可用公告，缺少记录时请按实际披露情况核对',kind:'ANNOUNCEMENT'}
].map(r=>({...r,kind:r.kind as Kind,count:active.value.filter(r.ok).length})))
const check=computed(()=>qItems.value.find(q=>q.id===issue.value))
const filtered=computed(()=>overview.value.funds.filter(f=>
 (!check.value||(f.status===1&&!check.value.ok(f)))&&
 (!type.value||type.value===f.type)&&(!status.value||(status.value==='pending'?f.status===1&&!f.eligible:status.value===String(f.status)))&&
 [f.name,f.full,f.code,f.company,f.managers].join(' ').toLowerCase().includes(search.value.trim().toLowerCase())))
const logs=computed(()=>batches.value.filter(b=>(!logType.value||logType.value===b.kind)&&(!logDay.value||b.createdAt.startsWith(logDay.value))&&
 [b.batchNo,b.source,b.operator,b.factorBatch].join(' ').toLowerCase().includes(logQuery.value.trim().toLowerCase())))
watch([status,type,search,issue],()=>page.value=1)
watch([logDay,logQuery,logType],()=>logPage.value=1)
function clear(){status.value=type.value=search.value=issue.value='';page.value=1}
function clearLog(){logDay.value=logQuery.value=logType.value='';logPage.value=1}
function go(name:Tab,k?:Kind){
 if(!pending.value)router.push({path:'/fund-data',query:{tab:name,...(k?{kind:k}:{})}})
}
function logFor(no:string){clearLog();logQuery.value=no;go('history')}
function inspect(id:string){clear();issue.value=id;go('archive')}
function loadKind(k:Kind){drawer.value=false;go('import',k)}
onBeforeRouteLeave(()=>!pending.value)
async function refresh(){
 loading.value=true
 error.value=''
 try{
  const [data,b,rejected]=await Promise.all([
   getData<Overview>('/api/fund-admin/overview'),getData<Batch[]>('/api/research-activity/import/batches'),
   getData<typeof failures.value>('/api/research-activity/import/rejections')
  ])
  failures.value=rejected
  overview.value=data;batches.value=b
  page.value=Math.max(1,Math.min(page.value,Math.ceil(filtered.value.length/15)))
  logPage.value=1
 } catch(e){error.value=message(e)}
 finally{loading.value=false}
}
onMounted(refresh)
function show(f?:Fund,edit=false){
 focused.value=f
 editing.value=edit||!f
 draft.value=f?profileRow(f):fields.map(()=>'')
 formError.value=''
 drawer.value=true
}
async function save(){
 if(saving.value)return
 saving.value=true;formError.value=''
 const old=focused.value
 const data:ImportInput={kind:'FUND',source:(old?'编辑基金 ':'新增基金 ')+draft.value[0],rows:[draft.value.map(v=>v.trim())],mode:old?'edit':'create',version:old?.version}
 try{
  const p=await previewData(data)
  if(p.errors||!p.token){formError.value=p.rows[0]?.message||'请核对必填项';return}
  const removed=old?profileRow(old).flatMap((v,i)=>v&&!data.rows[0][i]?[schemas.FUND.columns[i]]:[]):[]
  await ElMessageBox.confirm(data.rows[0][1]+'（'+data.rows[0][0]+'） · '+p.rows[0].message+(removed.length?'。将清空'+removed.join('、'):''),
   old?'保存档案变更':'确认新增基金',{confirmButtonText:'确认保存',cancelButtonText:'返回编辑'})
  await importData(data,p.token)
  drawer.value=false;clear()
  if(!old)search.value=data.rows[0][0]
  ElMessage.success(old?'基金档案已更新':'已建档，导入净值后可检查研究样本资格')
  await refresh()
 }catch(e){if(e!=='cancel'&&e!=='close')formError.value=message(e)}
 finally{saving.value=false}
}
async function changeStatus(f:Fund){
 if(pending.value)return
 const act=f.status?'停用':'启用'
 try{
  await ElMessageBox.confirm('确认'+act+'「'+f.name+'」？'+(f.status?'停用后将退出研究样本，历史数据仍保留。如有在用业务引用将阻止停用。':'启用后可导入净值。进入研究样本仍需满足 252 个共同观测日。'),act+'基金',{type:'warning',confirmButtonText:'确认'+act,cancelButtonText:'取消'})
  saving.value=true
  await postData<Receipt>('/api/fund-admin/status',{code:f.code,status:f.status?0:1,version:f.version})
  ElMessage.success('已'+act+' '+f.name);await refresh()
 }catch(e){if(e!=='cancel'&&e!=='close')error.value=message(e)}
 finally{saving.value=false}
}
async function exportList(){
 const {downloadCsv}=await import('./fundSheet')
 if(tab.value==='history')return downloadCsv('基金导入记录',[['批次号','类型','来源','操作人','行数','登记时间','起始日期','截止日期','因子批次'],...logs.value.map(b=>[b.batchNo,kindTitle(b.kind),b.source,b.operator,String(b.rowCount),b.createdAt,b.fromDay,b.toDay,b.factorBatch||''])])
 downloadCsv('基金档案',[schemas.FUND.columns,...filtered.value.map(profileRow)])
}
const meta=(f:Fund)=>[
 ['单位净值',f.nav??'—'],['最新净值日',f.navDate],['有效观测日',f.days+' 日'],['分析状态',label(f)],
 ['单日波动 ≥ 10%',f.move],['持仓报告日',f.holdingDate],['行业报告日',f.industryDate],['最新公告日',f.announcementDate]
]
</script>
<template>
 <section class="fund-admin" v-loading="loading">
  <div class="fd-title fd-line">
   <div><h1>基金数据管理</h1><span>最新净值日 {{overview.navDate||'—'}}　·　研究样本截至 {{overview.commonDate||'—'}}</span></div>
   <div class="fd-line">
    <el-button text :icon="Refresh" :disabled="pending" @click="refresh">刷新</el-button>
    <el-button v-if="tab!=='import'" :icon="Upload" @click="loadKind('NAV')">导入数据</el-button>
    <el-button type="primary" :icon="Plus" :disabled="pending" @click="show()">新增基金</el-button>
   </div>
  </div>
  <div class="fd-tabs" aria-label="管理功能">
   <button v-for="(name,t) in tabs" :key="t" :disabled="pending" :aria-pressed="tab===t" @click="go(t)">{{name}}</button>
  </div>
  <el-alert v-if="error" type="error" :title="error" show-icon @close="error=''" />
  <template v-if="tab==='archive'">
   <div class="fd-toolbar">
    <el-input v-model="search" class="fd-query" clearable :prefix-icon="Search" placeholder="基金代码、名称、公司或经理" />
    <el-select v-model="type" clearable placeholder="全部类型" aria-label="基金类型筛选"><el-option v-for="t in overview.types" :key="t" :label="t" :value="t"/></el-select>
    <el-select v-model="status" clearable placeholder="全部状态" aria-label="状态筛选">
     <el-option label="已启用" value="1"/><el-option label="已停用" value="0"/><el-option label="净值样本不足" value="pending"/>
    </el-select>
    <el-button link type="primary" @click="clear">重置</el-button>
    <div class="fd-spacer"></div>
    <el-button :icon="Download" :disabled="!filtered.length" @click="exportList">导出档案</el-button>
   </div>
   <div v-if="check" class="fd-notice fd-line">
    <span>{{check.name}}待核对 · 以下基金未达到该项覆盖条件</span>
    <div><el-button link type="primary" @click="loadKind(check.kind)">补充数据</el-button><el-button link @click="clear">清除条件</el-button></div>
   </div>
   <div class="fd-caption fd-line"><span>共 <b>{{filtered.length}}</b> 只基金</span><span>全库启用 {{active.length}} 只　·　纳入研究样本 {{ready}} 只</span></div>
   <div class="fd-scroll">
    <table aria-label="基金档案"><thead><tr><th>基金名称 / 代码</th><th>基金类型</th><th>基金公司</th><th>风险</th><th class="num">单位净值</th><th>净值日期</th><th class="num">观测日</th><th>研究状态</th><th class="fd-endcol">操作</th></tr></thead>
     <tbody>
      <tr v-for="f in filtered.slice((page-1)*15,page*15)" :key="f.id" :data-fund="f.code">
       <td><button class="fd-name" @click="show(f)">{{f.name}}</button><small>{{f.code}}</small></td>
       <td>{{f.type}}</td><td class="fd-clip" :title="f.company">{{f.company}}</td><td>R{{f.risk}}</td>
       <td class="num">{{f.nav==null?'—':Number(f.nav).toFixed(4)}}</td>
       <td :class="{'fd-lag':f.lag}" :title="f.lag?'早于全库最新净值日':''">{{f.navDate||'—'}}<small v-if="check?.id==='move'&&f.move">最近大幅波动 {{f.move}}</small></td><td class="num">{{f.days}}</td>
       <td><span class="fd-state" :class="!f.status?'off':f.eligible?'ok':'wait'">{{label(f)}}</span></td>
       <td class="fd-endcol"><el-button link type="primary" @click="show(f)">详情</el-button><el-button link type="primary" @click="show(f,true)">编辑</el-button>
        <el-button link :type="f.status?'info':'primary'" :disabled="saving" @click="changeStatus(f)">{{f.status?'停用':'启用'}}</el-button></td>
      </tr>
     </tbody>
    </table>
   </div>
   <el-empty v-if="!filtered.length&&!loading" description="没有符合条件的基金" :image-size="60"/>
   <el-pagination v-model:current-page="page" :page-size="15" :pager-count="5" :total="filtered.length" layout="prev, pager, next" hide-on-single-page/>
  </template>
  <FundImportPanel v-if="tab==='import'" ref="importer" :key="initial" :initial="initial" @saved="refresh" @history="logFor" />
  <section v-if="tab==='quality'" class="fd-quality">
   <div class="fd-toolbar"><h2>数据覆盖</h2><span>按 {{active.length}} 只启用基金统计，最近因子观测日 {{overview.factorDate||'—'}}</span></div>
   <div class="fd-scroll">
    <table aria-label="质量检查">
     <thead><tr><th>检查项</th><th>覆盖基金</th><th>覆盖率</th><th>检查口径</th><th class="fd-endcol">操作</th></tr></thead>
     <tbody><tr v-for="q in qItems" :key="q.id">
      <td><b>{{q.name}}</b></td><td>{{q.count}} / {{active.length}}</td>
      <td><div class="fd-meter"><span><i :style="{width:100*q.count/(active.length||1)+'%'}"></i></span>{{active.length?+(q.count*100/active.length).toFixed(1)+'%':'—'}}</div></td>
      <td class="fd-wrap">{{q.note}}</td>
      <td class="fd-endcol"><el-button v-if="q.count<active.length" link type="primary" @click="inspect(q.id)">查看 {{active.length-q.count}} 只</el-button><span v-else class="fd-good">已覆盖</span>
      <el-button link type="primary" @click="loadKind(q.kind)">导入</el-button></td>
     </tr></tbody>
    </table>
   </div>
   <div class="fd-toolbar"><h2>指数行情</h2><span>共 {{overview.indices.length}} 条指数序列</span><el-button link type="primary" @click="loadKind('INDEX')">导入指数日线</el-button></div>
   <div class="fd-scroll" v-if="overview.indices.length">
    <table><thead><tr><th>指数代码</th><th>名称</th><th>行情条数</th><th>最新日期</th></tr></thead>
     <tbody><tr v-for="d in overview.indices" :key="d.code"><td>{{d.code}}</td><td>{{d.name}}</td><td>{{d.days}}</td><td>{{d.lastDate}}</td></tr></tbody>
    </table>
   </div>
   <p v-else class="fd-muted">尚未导入指数行情。</p>
  </section>
  <section v-if="tab==='history'">
   <div class="fd-toolbar">
    <el-input class="fd-query" clearable :prefix-icon="Search" v-model="logQuery" placeholder="批次号、来源说明或操作人"/>
    <el-select clearable v-model="logType" placeholder="全部数据类型" aria-label="记录类型">
     <el-option v-for="k in kinds" :key="k" :value="k" :label="schemas[k].title"/>
    </el-select>
    <el-date-picker type="date" v-model="logDay" value-format="YYYY-MM-DD" placeholder="导入日期"/>
    <el-button link type="primary" @click="clearLog">重置</el-button><div class="fd-spacer"></div>
    <el-button :disabled="!logs.length" @click="exportList" :icon="Download">导出记录</el-button>
   </div>
   <p class="fd-caption">共 {{logs.length}} 条记录 · 包含最近 500 个成功批次及档案变更。未写入的数据不计入成功批次。</p>
   <div class="fd-scroll">
    <table aria-label="导入记录">
     <thead><tr><th>写入时间</th><th>数据类型</th><th>来源或操作</th><th>操作人</th><th class="num">行数</th><th>数据日期</th><th>因子同步</th><th class="fd-endcol">批次</th></tr></thead>
     <tbody><tr v-for="b in logs.slice((logPage-1)*15,logPage*15)" :key="b.batchNo">
      <td>{{b.createdAt}}</td><td>{{kindTitle(b.kind)}}</td><td class="fd-clip" :title="b.source">{{b.source}}</td><td>{{b.operator}}</td><td class="num">{{b.rowCount}}</td>
      <td>{{b.fromDay}}{{b.toDay!==b.fromDay?' 至 '+b.toDay:''}}</td><td>{{b.factorState==='SUCCESS'?'已同步':b.factorState||'—'}}</td>
      <td class="fd-endcol"><el-button link type="primary" @click="history=b">查看详情</el-button></td>
     </tr></tbody>
    </table>
   </div>
   <el-empty v-if="!logs.length&&!loading" description="暂无匹配的导入记录" :image-size="68"/>
   <el-pagination v-model:current-page="logPage" :total="logs.length" :page-size="15" :pager-count="5" layout="prev, pager, next" hide-on-single-page/>
   <details class="fd-rejected">
    <summary>写入失败记录（{{failures.length}}）</summary>
    <p class="fd-hint">取自系统审计的最近 100 次失败提交。预览阶段发现的异常可在导入页下载，不会写入批次。</p>
    <div v-if="failures.length" class="fd-scroll"><table aria-label="写入失败记录">
     <thead><tr><th>时间</th><th>操作人</th><th>操作</th><th>原因</th></tr></thead>
     <tbody><tr v-for="r in failures" :key="r.id"><td>{{r.createdAt}}</td><td>{{r.operator}}</td><td>{{r.actionName}}</td><td>{{r.reason}}</td></tr></tbody>
    </table></div>
   </details>
   <el-dialog :model-value="!!history" @close="history=undefined" title="批次详情" width="min(590px,95vw)" append-to-body>
    <dl class="fd-facts" v-if="history">
     <dt>批次号</dt><dd>{{history.batchNo}}</dd><dt>来源或操作</dt><dd>{{history.source}}</dd>
     <dt>写入结果</dt><dd>{{kindTitle(history.kind)}} · {{history.rowCount}} 行</dd>
     <dt>数据日期</dt><dd>{{history.fromDay}} 至 {{history.toDay}}</dd>
     <dt>操作人</dt><dd>{{history.operator}}</dd><dt>写入时间</dt><dd>{{history.createdAt}}</dd>
     <template v-if="history.factorBatch"><dt>因子批次</dt><dd>{{history.factorBatch}}</dd><dt>同步状态</dt><dd>{{history.factorState==='SUCCESS'?'已同步':history.factorState}}</dd></template>
    </dl>
   </el-dialog>
  </section>
  <section v-if="tab==='sources'">
   <div class="fd-toolbar"><h2>数据来源</h2></div>
   <div class="fd-scroll">
    <table aria-label="数据来源"><thead><tr><th>来源</th><th>方式</th><th>适用范围</th><th>状态</th><th class="fd-endcol">操作</th></tr></thead>
     <tbody>
      <tr><td>本地历史样本</td><td>随库初始化</td><td>基金档案及历史净值</td><td>已载入</td><td class="fd-endcol"><el-button link type="primary" @click="go('quality')">查看覆盖</el-button></td></tr>
      <tr><td>文件及表格</td><td>Excel / CSV / TSV / 粘贴</td><td>档案、净值、指数、持仓、行业、公告</td><td class="fd-good">可用</td><td class="fd-endcol"><el-button link type="primary" @click="loadKind('NAV')">导入数据</el-button></td></tr>
      <tr><td>外部数据服务</td><td>后端接口</td><td>待配置授权来源及字段映射</td><td>预留</td><td class="fd-endcol">尚未接入</td></tr>
     </tbody>
    </table>
   </div>
   <p class="fd-hint">当前仅支持手动更新。可将获得授权的数据导出为表格，经预览确认后导入。来源说明中请勿填写密钥或账号密码。</p>
  </section>
  <el-dialog v-model="drawer" :title="!focused?'新增基金':editing?'编辑基金档案':'基金档案详情'" width="min(740px,95vw)" append-to-body class="fd-dialog" :close-on-click-modal="false" :close-on-press-escape="!saving" :show-close="!saving">
   <form v-if="editing" class="fd-form" @submit.prevent="save">
    <label v-for="(col,i) in schemas.FUND.columns" :key="col" :class="{wide:i===5||i===9}">
     <span>{{col}}<em v-if="i<5" aria-hidden="true"> *</em></span>
     <select v-if="i===3" v-model="draft[i]" :disabled="saving" required aria-label="风险等级"><option value="" disabled>请选择</option><option v-for="r in 5" :key="r" :value="String(r)">R{{r}}</option></select>
     <input v-else v-model="draft[i]" :name="fields[i]" :aria-label="col" :disabled="saving||(i===0&&!!focused)" :required="i<5"
      :type="i===7||i===11?'date':'text'" :list="i===2?'fd-type':i===4?'fd-company':undefined"
      :placeholder="({0:'6 位数字，保存后不可更改',2:'搜索已有类型或输入新类型',4:'匹配已有公司或输入新公司',6:'多位经理用顿号分隔',10:'与规模日期同时填写'} as Record<number,string>)[i]||''"/>
    </label>
    <datalist id="fd-type"><option v-for="t in overview.types" :key="t" :value="t"/></datalist>
    <datalist id="fd-company"><option v-for="t in overview.companies" :key="t" :value="t"/></datalist>
   </form>
   <template v-else-if="focused">
    <dl class="fd-facts"><template v-for="(col,i) in schemas.FUND.columns" :key="col"><dt>{{col}}</dt><dd>{{i===3?'R'+focused.risk:profileRow(focused)[i]||'—'}}</dd></template></dl>
    <dl class="fd-facts"><template v-for="[k,v] in meta(focused)" :key="k"><dt>{{k}}</dt><dd>{{v??'—'}}</dd></template></dl>
   </template>
   <p role="alert" v-if="formError" class="fd-error">{{formError}}</p>
   <template #footer>
    <el-button @click="drawer=false" :disabled="saving">{{editing?'取消':'关闭'}}</el-button>
    <el-button v-if="editing" type="primary" @click="save" :loading="saving">保存档案</el-button>
    <template v-else>
     <el-button v-if="focused?.status" @click="router.push('/funds/'+focused.id)">查看行情与披露</el-button>
     <el-button v-if="focused?.status" @click="loadKind('NAV')">导入数据</el-button>
     <el-button type="primary" @click="editing=true">编辑档案</el-button>
    </template>
   </template>
  </el-dialog>
 </section>
</template>
