import {factorSnapshot} from './factor-pick.js'

// Only these established factors share the same 0–100 scale.
const axes={MOMENTUM:'动量',STABILITY:'稳定',BALANCED:'均衡',STYLE_GROW:'进取成长',STYLE_DEF:'低波防御'}
const score=n=>n==null?'—':n.toFixed(2)
const percent=n=>Number(n.toFixed(2))+'%'
const size=500

function summarize(factors,funds,total){
 return factors.map(({factor,values})=>{
   const parts=funds.map(f=>{
     const n=values.get(f.code)
     return n>=0&&n<=100?n:null
   })
   let count=0,weight=0,sum=0,weighted=0
   parts.forEach((n,i)=>{
     if(n==null||!(funds[i].weight>0))return
     const w=Number(funds[i].weight)
     count++;sum+=n;weight+=w;weighted+=n*w
   })
   return {code:factor.code,name:factor.name||axes[factor.code],parts,count,coverage:100*(weight/total),
     actual:weight?weighted/weight:null,equal:count?sum/count:null}
 })
}

function radar(rows){
 if(rows.length<3)return ''
 const point=(i,r)=>{
   const a=2*Math.PI*i/rows.length
   return [200+r*Math.sin(a),152-r*Math.cos(a)].map(x=>+x.toFixed(2))
 }
 const polygon=radius=>rows.map((row,i)=>point(i,radius(row))).join(' ')
 const grid=[25,50,75,100]
 const series=key=>`<g class="pp-${key}"><polygon points="${polygon(r=>r[key]*1.08)}"/>
   ${rows.map((r,i)=>{
     const [x,y]=point(i,r[key]*1.08)
     return `<circle cx="${x}" cy="${y}" r="3.5"><title>${axes[r.code]} · ${key==='actual'?'组合加权':'成分等权'} ${score(r[key])}</title></circle>`
   }).join('')}</g>`
 return `<svg class="pp-radar" viewBox="0 0 400 304" role="img" aria-label="组合加权与成分等权评分雷达图，中心为 0 分，外圈为 100 分。各项得分见表格。">
  ${grid.map(n=>`<polygon points="${polygon(()=>n*1.08)}" fill="none" stroke="var(--line)"/>`).join('')}
  ${rows.map((r,i)=>{
    const [x,y]=point(i,108),[tx,ty]=point(i,134)
    return `<path d="M200 152 L${x} ${y}" stroke="var(--line)"/><text x="${tx}" y="${ty+5}" text-anchor="middle">${axes[r.code]}</text>`
  }).join('')}
  ${series('actual')}${series('equal')}
  ${grid.map(n=>`<text x="207" y="${155-n*1.08}" class="pp-scale">${n}</text>`).join('')}
 </svg>`
}

export function createPortfolioProfile({request,esc,btn}){
 let generation=0,cache
 async function read(meta,cutoff){
   const path='/quant-api/factors/'+meta.kind.toLowerCase()+'/value?'
   const query=page=>request(path+new URLSearchParams({factorId:meta.id,endDate:cutoff,page,size}))
   const rows=await query(1)
   const snapshot=factorSnapshot(rows,cutoff)
   // A page can end in the middle of a large cross-section.
   let page=1,last=rows
   while(snapshot.date&&last.length===size&&last.at(-1).dataDate===snapshot.date){
     last=await query(++page)
     const next=factorSnapshot(last,snapshot.date)
     if(next.date!==snapshot.date)break
     for(const [code,n] of next.values)snapshot.values.set(code,n)
   }
   return snapshot
 }
 async function load(factors,cutoff){
   const workspace=await request('/quant-api/factors/workspace')
   const metas=factors.map(f=>{
     const m=workspace.factors.find(t=>t.code===f.code&&t.kind===f.kind&&t.status==='ACTIVE')
     if(!m||m.version!==f.version)throw Error('因子版本或启用状态已变化，请刷新页面。')
     return m
   })
   // Step back only the newer series. Never mix observation dates.
   const snaps=await Promise.all(metas.map(m=>read(m,cutoff)))
   const live=snaps.map((s,i)=>s.date?i:-1).filter(i=>i>=0)
   if(!live.length)return null
   for(;;){
     const date=live.map(i=>snaps[i].date).sort()[0]
     if(!date)return null
     const newer=live.filter(i=>snaps[i].date>date)
     if(!newer.length)return {date,rows:factors.map((factor,i)=>({factor,values:snaps[i].values}))}
     await Promise.all(newer.map(async i=>{snaps[i]=await read(metas[i],date)}))
   }
 }
 function detail(rows,funds){
   return `<details class="pp-detail"><summary>成分因子明细（${funds.length} 只）</summary>
     <div class="scroll"><table aria-label="各成分基金原始因子分数"><thead><tr><th>基金名称 / 代码</th><th>配置权重</th>
     ${rows.map(r=>`<th>${esc(r.name)}</th>`).join('')}</tr></thead><tbody>
     ${funds.map((f,i)=>`<tr><td>${esc(f.name)}<small>${esc(f.code)}</small></td><td>${percent(Number(f.weight))}</td>
       ${rows.map(r=>`<td>${score(r.parts[i])}</td>`).join('')}</tr>`).join('')}
     </tbody></table></div></details>`
 }
 function render(data,ctx,total){
   const {funds,date}=ctx,rows=summarize(data.rows,funds,total)
   const valid=rows.filter(r=>r.actual!=null),coverage=rows.map(r=>r.coverage)
   const low=Math.min(...coverage),high=Math.max(...coverage)
   const main=valid.slice().sort((a,b)=>Math.abs(b.actual-b.equal)-Math.abs(a.actual-a.equal))[0]
   const diff=main?main.actual-main.equal:0
   const same=valid.length>=3&&Math.abs(diff)<.005
   const insight=Math.abs(diff)>=.005
     ?`与成分等权相比，${esc(main.name)}变化最大，${diff>0?'高':'低'} ${score(Math.abs(diff))} 分。`
     :same?'各项评分与成分等权一致，两条雷达线重合。':''
   const warnings=[]
   if(low<100-1e-8)warnings.push('部分因子覆盖不足。缺值用「—」表示，按该项有分数的成分重新分配权重。')
   if(valid.length<3)warnings.push('同日有效因子不足 3 项，暂不绘制雷达图。')
   if(valid.some(r=>r.count===1))warnings.push('部分因子仅覆盖 1 只基金，样本不足以比较权重差异。')
   return `<div class="pp" data-profile-ready data-profile-date="${esc(data.date)}">
     <div class="pp-meta"><h2>组合因子画像</h2><span>观测日 <b>${esc(data.date)}</b>${data.date!==date?'　共同净值日 '+esc(date):''}</span>
       <span>权重覆盖率 <b>${percent(low)}${high-low>1e-8?' – '+percent(high):''}</b></span>
       <div class="pp-legend"><span>组合加权</span><span>成分等权</span></div>
     </div>
     ${insight?`<p class="pp-insight">${insight}</p>`:''}
     ${warnings.length?`<p class="pp-warn">${warnings.join('')}</p>`:''}
     <div class="pp-plot">${radar(valid)}<div class="scroll">
     <table aria-label="因子评分对照"><thead><tr><th>因子</th><th>组合加权</th><th>成分等权</th><th>分差</th><th>覆盖权重</th></tr></thead><tbody>
     ${rows.map(r=>{
       const diff=r.actual==null?null:r.actual-r.equal
       const attrs=diff==null?'':`data-factor-code="${r.code}" data-score="${r.actual}" data-equal-score="${r.equal}"`
       return `<tr ${attrs} data-coverage="${r.coverage}"><td>${esc(r.name)}</td>
       <td><b>${score(r.actual)}</b>${diff==null?'':`<div class="pp-track"><i style="width:${r.actual}%"></i><em style="left:${r.equal}%"></em></div>`}</td>
       <td>${score(r.equal)}</td><td>${diff>=0.005?'+':''}${score(diff!=null&&Math.abs(diff)<0.005?0:diff)}</td><td title="有效成分 ${r.count} 只">${percent(r.coverage)}</td></tr>`
     }).join('')}</tbody></table></div></div>
     <p class="pp-note">画像采用同一观测日的因子评分（0–100 分），不随收益区间切换。组合加权使用当前配置权重，成分等权取同一批有效成分的平均分。分差为加权分减等权分。画像反映评分特征，不代表收益归因。</p>
     ${detail(rows,funds)}</div>`
 }
 async function mount(el,ctx){
   const ticket=++generation
   if(!el)return
   const factors=Object.keys(axes).map(code=>ctx.factors?.find(f=>f.code===code&&(!f.status||f.status==='ACTIVE'))).filter(Boolean)
   const total=ctx.funds.reduce((sum,f)=>sum+(Number(f.weight)>0?Number(f.weight):0),0)
   if(!total||!ctx.date||!factors.length){
     el.innerHTML='<p class="empty">样本不足，请检查组合成分、共同净值日和已启用的评分因子。</p>'
     return
   }
   el.innerHTML='<p class="empty" role="status">正在读取同一观测日的因子评分…</p>'
   const key=JSON.stringify([ctx.date,factors.map(f=>[f.kind,f.code,f.version])])
   if(cache?.key!==key)cache={key,promise:load(factors,ctx.date)}
   try{
     const data=await cache.promise
     if(ticket!==generation)return
     el.innerHTML=data?render(data,ctx,total):'<p class="empty">样本不足，截至 '+esc(ctx.date)+' 未找到同日因子评分。</p>'
   }catch(err){
     if(ticket!==generation)return
     cache=null
     el.innerHTML=`<div class="empty" role="alert">因子评分读取失败。${esc(err.message||'')} <button type="button" data-profile-retry>重试</button></div>`
     el.querySelector('[data-profile-retry]').addEventListener('click',()=>{if(ticket===generation)mount(el,ctx)})
   }
 }
 return {mount,invalidate(){generation++;cache=null}}
}

