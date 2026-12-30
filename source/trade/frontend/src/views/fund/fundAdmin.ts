import http from '@/api/http'
import type { ApiResponse } from '@/types/common'

export interface Fund {
 id:number; code:string; name:string; type:string; risk:number; company:string; full:string; managers:string
 start:string; bank:string; bench:string; scale:string; scaleDate:string; status:number; version:string
 navDate:string; nav:number|null; days:number; move:string|null; eligible:boolean; lag:boolean
 holdings:number; holdingDate:string; industries:number; industryDate:string; announcements:number; announcementDate:string
}
export interface Overview {
 funds:Fund[]; companies:string[]; types:string[]; indices:{code:string;name:string;days:number;lastDate:string}[]
 navDate:string; commonDate:string; factorDate:string
}
export const schemas={
 NAV:{title:'基金净值', columns:['基金代码','日期','单位净值','日涨幅（%）'], note:'相同基金同日的净值和涨幅会更新。导入成功后重算相关因子。请使用正式净值，涨幅 1.2% 填 1.2。'},
 FUND:{title:'基金档案',columns:['基金代码','基金简称','基金类型','风险等级','基金公司','基金全称','基金经理','成立日期','托管机构','业绩比较基准','规模（亿元）','规模日期'],note:'前五项必填。按基金代码新增或更新，空白选填项保留原值。风险填 R1–R5，经理用顿号分隔。规模与规模日期同时填写。'},
 INDEX:{title:'指数日线',columns:['指数代码','日期','指数名称','收盘点位','成交额（亿元）'],note:'同一指数同日的数据将整行更新，至少两个交易日才能绘制走势。'},
 HOLDING:{title:'基金持仓',columns:['基金代码','报告日','证券代码','证券名称','类型','占比（%）','市值（元）'],note:'同一基金同一报告日的持仓将整期替换。请一次提供该期完整清单，不能拆批。'},
 INDUSTRY:{title:'行业配置',columns:['基金代码','报告日','行业名称','占比（%）'],note:'同一基金同一报告日的行业配置将整期替换。请一次导入该期全部行业。'},
 ANNOUNCEMENT:{title:'基金公告',columns:['基金代码','发布日期','标题','正文'],note:'同基金、同日、同标题的公告将更新正文。有逗号或多行正文时，建议使用 Excel 文件。'}
}
export type Kind=keyof typeof schemas
export const kinds=Object.keys(schemas) as Kind[]
export const kindTitle=(key:string)=>schemas[key as Kind]?.title||key
export interface ImportInput {kind:Kind;source:string;rows:string[][];mode?:'create'|'edit'|'upsert';version?:string}
export interface Preview {
 token:string; added:number; updated:number; replaced:number; errors:number
 rows:{line:number;action:string;message:string}[]
}
export interface Receipt {batchNo:string;rowCount:number;factorBatch?:string;factorObservations?:number}
export interface Batch extends Receipt {kind:string;source:string;operator:string;fromDay:string;toDay:string;createdAt:string;factorState:string}

export async function getData<T>(path:string){
 return (await http.get<unknown,ApiResponse<T>>(path,{timeout:45000})).data
}
export async function postData<T>(path:string,body:unknown){
 return (await http.post<unknown,ApiResponse<T>>(path,body,{timeout:150000})).data
}
const endpoint=(data:ImportInput)=>data.kind==='FUND'?'/api/fund-admin':'/api/research-activity/import'
export const previewData=(data:ImportInput)=>postData<Preview>(endpoint(data)+'/preview',data)
export const importData=(data:ImportInput,token:string)=>postData<Receipt>(endpoint(data)+(data.kind==='FUND'?'/import':''),{...data,token})
export const message=(e:unknown)=>(e as any)?.response?.data?.message||(e as Error)?.message||'请求失败，请重试'
export const fields=['code','name','type','risk','company','full','managers','start','bank','bench','scale','scaleDate'] as const
export const profileRow=(f:Fund)=>fields.map(k=>String(f[k]??''))
export const label=(f:Fund)=>!f.status?'已停用':!f.days?'待补净值':!f.eligible?'样本不足':'已纳入'

// All providers return a sheet of text cells. External providers must retrieve
// credentials on the server. They go through the same preview and confirmation.
export interface DataSource {
 id:string
 title:string
 read:(kind:Kind,input:File|string)=>Promise<string[][]>
}
export const sources:DataSource[]=[
 {id:'file',title:'上传文件',read:async(_,file)=>(await import('./fundSheet')).readSheet(file as File)},
 {id:'paste',title:'粘贴数据',read:async(_,text)=>(await import('./fundSheet')).parseDelimited(String(text))}
]

// Units in a header are part of the contract. Never silently interpret 万元 as 元.
const cleanHeader=(s:string)=>s.trim().replace(/[（(][%％][）)]|\s|\uFEFF/g,'').replace(/\(/g,'（').replace(/\)/g,'）')
const aliases:Record<string,string>={'净值日期':'日期','净值日':'日期','日增长率':'日涨幅','基金名称':'基金简称','风险级别':'风险等级','管理规模（亿元）':'规模（亿元）','报告日期':'报告日','公告标题':'标题','公告正文':'正文','基金管理人':'基金公司','公告日期':'发布日期'}
export function normalizeSheet(kind:Kind,input:string[][],hasHeader:boolean){
 const columns=schemas[kind].columns
 const rows=input.filter(row=>row.some(c=>c.trim()!==''))
 let map:number[]|null=null
 if(hasHeader&&rows.length){
  const header=rows.shift()!.map(c=>aliases[cleanHeader(c)]||cleanHeader(c))
  map=columns.map(c=>header.indexOf(cleanHeader(c)))
  const missing=columns.filter((_,i)=>map![i]<0&&(kind!=='FUND'||i<5))
  if(missing.length)throw Error('表头缺少「'+missing.join('、')+'」。请使用标准模板或切换为无表头。')
  if(new Set(header.filter(Boolean)).size!==header.filter(Boolean).length)throw Error('表头有重名列，请核对。')
  const known=columns.map(cleanHeader)
  const extra=header.filter(h=>h&&!known.includes(h))
  if(extra.length)throw Error('无法识别列「'+extra.join('、')+'」，请按标准模板整理。')
  if(rows.some(row=>row.some((cell,i)=>cell.trim()&&!header[i])))throw Error('发现没有表头的数据列，请核对分隔符和列数。')
 }
 if(!rows.length||rows.length>2000)throw Error('每批需提供 1–2,000 行数据，不含表头。')
 return rows.map(row=>{
  const values=(map?map.map(i=>row[i]??''):row).map(s=>s.trim())
  if(kind==='FUND'&&values.length>=5)while(values.length<columns.length)values.push('')
  if(kind!=='INDEX'&&/^\d{1,5}$/.test(values[0]))values[0]=values[0].padStart(6,'0')
  columns.forEach((c,i)=>{
   if(c.includes('（%）')&&values[i])values[i]=values[i].replace(/[%％]$/,'')
   if((c.endsWith('日期')||c.endsWith('日'))&&values[i])values[i]=values[i].replace(/^(\d{4})[-/](\d\d?)[-/](\d\d?)$/,(_,y,m,d)=>[y,m.padStart(2,'0'),d.padStart(2,'0')].join('-'))
  })
  return values
 })
}
