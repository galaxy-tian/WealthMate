// A request belongs to one dialog. Only the explicit assessment → entry
// transition may carry it over, and only for the same scoring snapshot.
export function admissionAi({$,btn,e,request}){
 const sessions=new WeakMap()
 const current=()=>$('dialog[open] [data-ai-panel]')
 const fields=[['wmThesis','research','入池理由'],['wmRisk','risk','主要风险']]
 function panel(id,x){
   return `<section class="sc-ai" data-ai-panel aria-label="入池研究分析">
     <div class="sc-ai-head"><b>研究解读</b><small role="status" data-ai-status></small>
       ${btn('重新分析','wmAiGenerate',id,'','data-ai-generate')}
     </div>
     <div data-ai-result aria-live="polite"></div>
     <small class="sc-disclaimer">${x.errors.length?'准入核验未通过，需先处理未通过项。':'分析仅供研究参考，最终由研究员确认。'}</small>
   </section>`
 }
 function session(id){
   const s=sessions.get(current())
   if(s?.body.fund===id)return s
 }
 function mount(id,x,from){
   const el=current()
   if(!el||!x)return
   const body={fund:id,version:x.version,date:x.date,score:x.score,rank:x.rank}
   const s=from&&JSON.stringify(from.body)===JSON.stringify(body)?from:{body}
   s.el=el
   sessions.set(el,s)
   s.fields=[]
   for(const [key,prop,name] of fields){
     const input=$('#'+key)
     if(!input)continue
     const field={input,prop,name,initial:input.defaultValue}
     input.addEventListener('input',()=>{field.edited=true},{once:true})
     s.fields.push(field)
   }
   if(!x.rank){
     el.querySelector('[data-ai-generate]').hidden=true
     el.querySelector('[data-ai-result]').textContent='有效样本不足，暂时无法分析。'
     return
   }
   if(!s.pending&&!s.result&&!s.error)generate(id)
   else display(s)
 }
 function display({el,body,pending,result,error,fields}){
   const generate=el.querySelector('[data-ai-generate]')
   generate.disabled=!!pending
   generate.textContent=pending?'分析中…':error?'重试':'重新分析'
   el.querySelector('[data-ai-status]').textContent=pending?'正在核对量化指标':error?'分析未完成':''
   const box=el.querySelector('[data-ai-result]')
   box.setAttribute('aria-busy',String(!!pending))
   if(pending){
     box.innerHTML='<p class="hint">正在分析同类表现与风险，可继续查看评分或填写研究意见。</p>'
   }else if(error){
     box.innerHTML=`<p data-ai-error role="alert" class="wm-warn">${e(error)} 仍可查看量化依据并按原流程操作。</p>`
   }else if(result){
     box.innerHTML=`<div data-ai-output>
       <p>${e(result.research)}</p>
       ${[['风险分析','risk'],['入池建议','advice']].map(([title,k])=>`<div><b>${title}</b><p>${e(result[k])}</p></div>`).join('')}
       ${fields.length?`<div class="sc-ai-draft">${btn('引用为草稿','wmAiApply',body.fund,'','data-ai-apply')}
         <small role="status" data-ai-note>仅更新尚未手动修改的入池理由和主要风险。</small></div>`:''}
     </div>`
   }else box.textContent=''
 }
 async function generate(id){
   const s=session(id)
   if(!s||s.pending)return
   const body=s.result?{...s.body,refresh:true}:s.body
   s.pending=true
   s.result=s.error=null
   display(s)
   try{
     const data=await request('/api/team/admission-ai','POST',body)
     if(!['research','risk','advice','model'].every(k=>typeof data?.[k]==='string'&&data[k].trim())){
       throw new Error('分析内容不完整，请重试。')
     }
     s.result=data
   }catch(err){
     s.error=err?.message||'暂时无法生成分析，请重试。'
   }finally{
     s.pending=false
     if(current()===s.el)display(s)
   }
 }
 function apply(id){
   const s=session(id)
   if(!s?.result||!s.fields.length||s.pending)return
   const notes=[]
   for(const field of s.fields){
     const {input,prop,name}=field,text=s.result[prop]
     if(field.edited||input.value!==field.initial)notes.push('已保留手填的'+name)
     else if(text.length>input.maxLength)notes.push(name+'超过字数上限，请手动摘录')
     else{
       input.value=text
       field.initial=input.value
       notes.push('已引用'+name)
     }
   }
   s.el.querySelector('[data-ai-note]').textContent=notes.join('，')+'。'
 }
 return {panel,mount,session,generate,apply}
}
