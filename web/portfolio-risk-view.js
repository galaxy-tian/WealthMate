import {portfolioRisk} from './portfolio-risk.mjs'

const fixed=(value,n=2)=>value==null?'—':Number(value.toFixed(n)).toFixed(n)
const gap=v=>(v>=0.005?'+':'')+fixed(v)
const pct=value=>value==null?'—':fixed(value)+'%'
const shade=value=>{
 if(value==null)return 'background:#f3f4f7;color:var(--sub)'
 const rgb=value<0?[4,116,110]:[85,52,176]
 const t=Math.abs(value)
 const bg=rgb.map((v,i)=>Math.round([246,247,251][i]*(1-t)+v*t))
 return `background:rgb(${bg.join(',')});color:${t>.56?'white':'var(--ink)'}`
}

export function createRiskView({esc,request,primary}){
 let current
 function diagnosis(state){
   const {busy,result,error,body}=state
   const btn=primary(busy?'诊断中…':error?'重试诊断':result?'重新诊断':'生成诊断','pfDiagnose','',busy)
   const description=busy?'正在复核组合数据并生成诊断，可继续查看下方图表。':
     result?`截至 ${body.date} · 近 ${body.period} 个共同观测日`:'结合权重、波动与成分联动，识别需要优先复核的风险。'
   return `<div class="pr-head"><h2>智能风险诊断</h2><span>${description}</span>${btn}</div>
     ${error?`<p data-diagnosis-error role="alert">${esc(error)}</p>`:''}
     ${result?`<dl data-diagnosis-ready>${[['组合概况',result.summary],['主要风险',result.risk],['复核建议',result.review]].map(([label,text])=>
     `<div><dt>${label}</dt><dd>${esc(text)}</dd></div>`).join('')}</dl>`:''}`
 }
 async function diagnose(state){
   if(state.busy||state!==current)return
   const update=()=>{
     if(state===current&&state.el.isConnected)state.el.querySelector('.pr-diagnosis').innerHTML=diagnosis(state)
   }
   state.busy=true
   state.result=state.error=null
   update()
   try{
     state.result=await request('/api/team/portfolio-diagnosis','POST',state.body)
   }catch(e){state.error=e.message||'暂时无法生成诊断，请重试。'}
   finally{state.busy=false;update()}
 }
 function contributions(rows){
   const ordered=rows.slice().sort((a,b)=>Math.abs(b.contribution)-Math.abs(a.contribution))
   const lo=Math.min(0,...rows.map(r=>r.contribution))
   const hi=Math.max(100,...rows.map(r=>r.contribution))
   const scale=v=>100*(v-lo)/(hi-lo)
   const bar=(n,kind)=>n==null?'':`<span class="pr-track" aria-hidden="true" style="--zero:${scale(0)}%"><i class="${kind}${n<0?' pr-offset':''}" style="left:${scale(Math.min(0,n))}%;width:${Math.abs(n)*100/(hi-lo)}%"></i></span>`
   return `<div class="pr-head"><h2>风险贡献分析</h2><span>按贡献绝对值排序</span></div>
    <div class="pr-list" role="table" aria-label="基金权重与风险贡献比较">
     <div class="pr-row pr-labels" role="row"><span role="columnheader">基金名称</span><span role="columnheader">年化波动</span>
       <span role="columnheader"><i></i>资金权重</span><span role="columnheader"><i></i>风险贡献</span><span role="columnheader">差额（百分点）</span></div>
     ${ordered.map(({weight,contribution:c,name,code,vol},i)=>`<div role="row" data-risk-code="${esc(code)}" data-contribution="${c??''}" class="pr-row${i>=8?' pr-more':''}">
       <div role="rowheader" class="pr-fund">${esc(name)}<small>${esc(code)}</small></div>
       <div role="cell" class="pr-vol">${pct(vol)}</div>
       <div role="cell" class="pr-weight">${bar(weight,'pr-capital')}<span>${pct(weight)}</span></div>
       <div role="cell" class="pr-risk">${bar(c,'pr-share')}<strong>${pct(c)}</strong></div>
       <div role="cell" class="pr-gap">${c==null?'—':gap(c-weight)}</div>
     </div>`).join('')}
    </div>
    ${rows.length>8?`<button type="button" class="pr-expand" aria-expanded="false">展开全部 ${rows.length} 只基金</button>`:''}
    <p class="pr-note">${rows[0].contribution==null?'组合波动为零，无法分解风险贡献。':'风险贡献表示各基金对组合历史波动的贡献占比。负值表示抵消部分波动，其他成分的贡献可能超过 100%。'}</p>`
 }
 function pairText(rows,correlations,i,j){
   const a=rows[i],b=rows[j],v=correlations[i][j]
   return `${a.name}（${a.code}）与 ${b.name}（${b.code}）${v==null?' · 波动为零，相关系数不可用':' · 相关系数 '+fixed(v,4)}`
 }
 function heatmap({rows,correlations,highest}){
   const {i:first,j:second}=highest||{}
   return `<div class="pr-head"><h2>基金相关性热力图</h2>
     <span class="pr-key">−1 <i></i> 0 <i></i> +1</span></div>
    <div class="pr-scroll" tabindex="0" aria-label="基金相关性矩阵，选择单元格查看明细">
    <div class="pr-matrix${rows.length>6?' pr-wide':''}" style="--count:${rows.length}" role="table" aria-label="日收益率相关系数">
      <div role="row"><span role="columnheader">基金代码</span>${rows.map(f=>`<span role="columnheader" title="${esc(f.name)}">${esc(f.code)}</span>`).join('')}</div>
      ${rows.map((f,i)=>`<div role="row"><span role="rowheader" title="${esc(f.name)}">${esc(f.code)}</span>${correlations[i].map((v,j)=>{
        if(i===j)return `<div role="cell" style="${shade(v)}">${fixed(v)}</div>`
        const title=esc(pairText(rows,correlations,i,j))
        return `<div role="cell"><button type="button" data-pair="${i},${j}" data-correlation="${v??''}" title="${title}" aria-label="${title}" aria-pressed="${i===first&&j===second}" style="${shade(v)}">${fixed(v)}</button></div>`
      }).join('')}</div>`).join('')}
    </div></div>
    <p class="pr-pair" aria-live="polite">${highest?'相关性最高的基金对　'+esc(pairText(rows,correlations,first,second)):'有效基金对不足，无法比较相关性。'}</p>
    <p class="pr-note">按共同观测日的日收益率计算 Pearson 相关系数。越接近 1 走势越同步，越接近 −1 越趋向反向变化。点击色块查看基金对。</p>`
 }
 function mount(el,{funds,date,period}){
   let risk
   try{risk=portfolioRisk(funds,period)}
   catch(e){el.textContent=e.message;return}
   const body={ids:funds.map(f=>Number(f.id)),weights:funds.map(f=>f.weight),date,period}
   const key=JSON.stringify(body)
   if(current?.key!==key)current={key,body}
   const state=current
   state.el=el
   el.innerHTML=`<div class="pr-diagnosis" aria-live="polite">${diagnosis(state)}</div>
     <div class="pr-charts${funds.length>4?' pr-stacked':''}">
      <div class="pr-contributions">${contributions(risk.rows)}</div>
      <div id="pfHeatmap">${heatmap(risk)}</div>
     </div>`
   el.onclick=event=>{
     const b=event.target.closest('button')
     if(!b)return
     event.stopPropagation()
     if(b.dataset.a==='pfDiagnose')return diagnose(state)
     if(b.classList.contains('pr-expand')){
       const expanded=el.querySelector('.pr-list').classList.toggle('pr-all')
       b.setAttribute('aria-expanded',expanded)
       b.textContent=expanded?'收起明细':'展开全部 '+funds.length+' 只基金'
     }
     if(b.dataset.pair){
       const [i,j]=b.dataset.pair.split(',').map(Number)
       el.querySelector('[data-pair][aria-pressed=true]')?.setAttribute('aria-pressed','false')
       b.setAttribute('aria-pressed','true')
       el.querySelector('.pr-pair').textContent=pairText(risk.rows,risk.correlations,i,j)
     }
   }
 }
 return {mount,invalidate(){current=null}}
}
