import {interval} from './analysis.mjs'
import {boxSummary,clamp,zoomWindow} from './distribution.mjs'
const signed=(x,n=2)=>Math.abs(x)<.5*10**(-n)?(0).toFixed(n)+'%':(x>0?'+':'')+x.toFixed(n)+'%'
const fmt=x=>Math.abs(x)<1e-8?'0':Number(x.toFixed(3))
const path=(points,x,y)=>points.map((v,i)=>(i?'L':'M')+x(i).toFixed(2)+' '+y(v).toFixed(2)).join('')
const line=(x,y,x2,y2,color,width=1,dash='')=>`<line x1="${x}" y1="${y}" x2="${x2}" y2="${y2}" stroke="${color}" stroke-width="${width}" stroke-dasharray="${dash}"/>`
const label=(x,y,text,align='middle')=>`<text x="${x}" y="${y}" text-anchor="${align}">${text}</text>`
const dot=(x,y,r,color,attr='')=>`<circle cx="${x}" cy="${y}" r="${r}" fill="${color}" stroke="white" stroke-width="1.5" ${attr}/>`
const ticks=(a,b,steps)=>{
 const d=(b-a||1)/steps,p=10**Math.floor(Math.log10(d)),s=([1,1.25,1.5,2,2.5,3,4,5,6,8,10].find(v=>v>=d/p)||10)*p
 const min=Math.floor(a/s)*s,max=Math.ceil(b/s)*s
 return {min,max:min===max?min+s:max,values:Array.from({length:Math.max(2,1+Math.round((max-min)/s))},(_,i)=>min+i*s)}
}
export function explore({lines,kind,esc,labels,comparison=false,onAction}){
 const total=labels.length,dd=kind==='dd'
 let start=0,n=total,cursor=total-1,showTip=false,highlight=-1,drag,anim=0,currentN=n
 const large=!comparison&&lines.length>6
 const hidden=new Set(large?lines.slice(1).map((_,i)=>i+1):[])
 let moving=false,pinned=false,manual=false,closed=false,brushing=false,timer,focus=0,summaries={}
 const legend=lines.map((l,i)=>`<button type="button" data-series="${i}" aria-pressed="${!hidden.has(i)}" title="点击切换显示"><i style="background:${l.color}"></i><span>${esc(l.name)}</span><strong style="color:${dd?'inherit':l.ret>0?'var(--up)':'var(--down)'}">${dd?l.dd.toFixed(2)+'%':signed(l.ret)}</strong></button>`).join('')
 const el=document.createElement('section')
 el.className='ex-chart'
 el.innerHTML=`${large?'<p class="hint">组合指标按全部 '+(lines.length-1)+' 只成分计算。默认显示组合曲线，点选图例可叠加成分走势。</p>':''}<div class="legend${large?' rf-legend':''}">${legend}</div>
 <div class="ex-tools"><span class="ex-window"></span><span class="ex-hint">滚轮缩放 · 拖动平移 · 双击还原</span>
 <button type="button" data-zoom="brush" aria-pressed="false">区间分析</button><button type="button" data-zoom="box">收益分布</button><button type="button" data-zoom="out" title="缩小" aria-label="缩小">−</button><button type="button" data-zoom="in" title="放大" aria-label="放大">＋</button><button type="button" data-zoom="reset" title="还原全部" aria-label="还原全部">↺</button><button type="button" data-zoom="full" aria-label="切换全屏" title="切换全屏">⛶</button></div>
 <div class="ex-main" tabindex="0" role="group" aria-label="组合趋势。加减号缩放，左右键移动，Home 还原"><svg class="ex-trend"></svg><div class="ex-tooltip" hidden></div><div class="pf-brush" hidden></div>
 <div class="ex-dist" hidden></div></div><div class="ex-track" title="点击或拖动定位"></div>`
 const $=s=>el.querySelector(s),$$=s=>el.querySelectorAll(s)
 const main=$('.ex-main'),tip=$('.ex-tooltip'),graph=$('.ex-trend'),track=$('.ex-track'),dist=$('.ex-dist')
 let W,H,L,R,X,Y,boxX,visible
 const indexAt=e=>clamp((e.clientX-main.getBoundingClientRect().left-L)/(R-L),0,1)
 const windowText=()=>labels[start]+' — '+labels[start+n-1]+'　·　'+n+' 日'
 const points=l=>dd?l.arr:l.daily
 const reduced=matchMedia('(prefers-reduced-motion: reduce)').matches
 function redraw(){
    if(!el.isConnected||!main.clientWidth)return
    W=main.clientWidth;H=main.clientHeight;L=W<600?40:56;R=W-12
    visible=lines.map((l,i)=>i).filter(i=>!hidden.has(i))
    $('.ex-window').textContent=windowText()
    $('[data-zoom=in]').disabled=n<=20
    $('[data-zoom=out]').disabled=n>=total
    $('[data-zoom=box]').textContent=dd?'回撤分布':'收益分布'
    $('[data-zoom=brush]').setAttribute('aria-pressed',brushing)
    $('.ex-hint').textContent=brushing?'横向拖选至少 2 个观测日':'滚轮缩放 · 拖动平移 · 双击还原'
    const all=visible.flatMap(i=>lines[i].arr.slice(start,start+n))
    const axis=ticks(Math.min(0,...all),Math.max(0,...all),5)
    X=j=>L+(R-L)*(j-start)/(n-1)
    Y=v=>16+(H-48)*(axis.max-v)/(axis.max-axis.min)
    const num=Math.max(2,Math.min(12,Math.floor((R-L)/108)))
    let html=axis.values.map(v=>line(L,Y(v),R,Y(v),Math.abs(v)<1e-7?'#b8b6c9':'#ecebf2')+label(L-8,Y(v)+4,fmt(v)+'%','end')).join('')
    for(let i=0;i<num;i++){
      const j=start+Math.round(i*(n-1)/(num-1))
      html+=label(X(j),H-8,labels[j].slice(W<600?5:0),i===0?'start':i===num-1?'end':'middle')
    }
    for(const i of [...visible].reverse()){
      const l=lines[i],data=l.arr.slice(start,start+n),d=path(data,k=>X(start+k),Y)
      if(!i&&!comparison)html+=`<defs><linearGradient id="wmRangeFill" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="${l.color}" stop-opacity=".08"/><stop offset="1" stop-color="${l.color}" stop-opacity="0"/></linearGradient></defs><path d="${d} L${R} ${H-32} L${L} ${H-32} Z" fill="url(#wmRangeFill)"/>`
      html+=`<g data-curve="${i}"><path d="${d}" stroke="${l.color}" stroke-width="${comparison?2:i?1.5:2.8}" stroke-linecap="round" stroke-linejoin="round" fill="none"/>`
      if(n<=60&&!moving)html+=data.map((v,k)=>dot(X(start+k),Y(v),n<=32?3.2:2.3,l.color)).join('')
      html+='</g>'
    }
    graph.innerHTML=html+'<g class="ex-cross"></g>'
    const base=lines[visible[0]].arr,low=Math.min(...base),high=Math.max(...base),x=i=>L+i*(R-L)/(total-1)
    track.innerHTML=`<svg><path d="${path(base,x,v=>23-18*(v-low)/(high-low||1))}" stroke="#a79cc6" fill="none"/><rect x="${x(start)}" width="${x(start+n-1)-x(start)}" y="1" height="26" fill="#6741bf" fill-opacity=".08" stroke="#a990df"/>${[start,start+n-1].map(j=>line(x(j),4,x(j),24,'#6037b0',3)).join('')}</svg>`
    refreshPanel()
    mark()
 }
 function hidePanel(){
   if(dist.hidden)return
   dist.classList.remove('shown')
   clearTimeout(timer)
   timer=setTimeout(()=>{if(!dist.classList.contains('shown'))dist.hidden=true},reduced?0:155)
 }
 function refreshPanel(){
   clearTimeout(timer)
   if(brushing||drag||moving||closed||!(pinned||manual||n<=40)){hidePanel();return}
   boxes()
 }
 function boxes(){
   const newly=dist.hidden||!dist.classList.contains('shown')
   clearTimeout(timer)
   dist.hidden=false
   const width=Math.min(488,W-8),w=width-32,h=150
   dist.style.width=width+'px'
   const vals=visible.flatMap(i=>points(lines[i]).slice(start,start+n))
   const axis=ticks(Math.min(...vals,0),Math.max(...vals,0),4)
   const y=v=>10+113*(axis.max-v)/(axis.max-axis.min)
   const gap=(w-52)/visible.length
   let html=axis.values.map(v=>line(44,y(v),w,y(v),Math.abs(v)<1e-8?'#b7b2c9':'#efedf5')+label(40,y(v)+4,fmt(v)+'%','end')).join('')
   summaries={}
   for(const [j,i] of visible.entries()){
     const l=lines[i],c=l.color,data=points(l).slice(start,start+n)
     const b=summaries[i]=boxSummary(data),{lo,q1,mid,q3,hi,out}=b
     const x=44+gap*(j+.5),bw=Math.min(26,gap*.52)
     const cap=v=>line(x-bw*.3,y(v),x+bw*.3,y(v),c,1.5)
     const short=l.name.replace(/^富伴\s*·\s*/,'')
     const maxChars=Math.max(2,Math.floor(gap/12))
     const name=!comparison&&!i?'组合':short.length>maxChars?(l.code||short.slice(0,maxChars-1)+'…'):short
     html+=`<g data-box="${i}" tabindex="0" aria-label="${esc(l.name)} 中位数 ${signed(mid,3)}" style="--c:${c}">
       <rect class="pf-hit" x="${x-gap/2}" width="${gap}" y="0" height="148" fill="transparent"/>
       <g class="pf-body" style="transform-origin:${x}px ${y(mid)}px;animation-delay:${j*18}ms">
       ${line(x,y(lo),x,y(q1),c,1.3)+line(x,y(q3),x,y(hi),c,1.3)+cap(lo)+cap(hi)}
       <rect x="${x-bw/2}" y="${y(q3)}" width="${bw}" height="${Math.max(1,y(q1)-y(q3))}" fill="${c}" fill-opacity="${i?.16:.3}" stroke="${c}" stroke-width="1.3"/>
       ${line(x-bw/2,y(mid),x+bw/2,y(mid),c,2.4)}
       </g>
       ${label(x,144,esc(name))}
       ${out.map((o,k)=>`<circle class="ex-out" data-j="${start+o.i}" tabindex="0" role="button" aria-label="定位 ${labels[start+o.i]} ${signed(o.v,3)}" cx="${x+(k%3-1)*Math.min(bw/3,7)}" cy="${y(o.v)}" r="3.5" fill="white" stroke="${c}" stroke-width="1.6"/>`).join('')}</g>`
   }
   const metric=interval(lines,start,n)
   dist.innerHTML=`<div class="pf-cap"><h3>${dd?'每日回撤分布':'日收益率分布'}</h3>
     <button data-zoom="pin" aria-pressed="${pinned}">${pinned?'取消固定':'固定'}</button><button data-zoom="close" aria-label="关闭分布">×</button></div>
     <div class="pf-sub">${labels[start]} — ${labels[start+n-1]}　·　${n} 日${n<20?'　短区间':''}<span class="ex-date"></span></div>
     <svg class="pf-boxes" viewBox="0 0 ${w} ${h}" aria-label="箱体表示中间 50% 样本，空心点为异常值">${html}</svg>
     <div class="pf-info"></div>
     ${comparison?'':`<div class="pf-sum">收益 ${signed(metric.ret)}　回撤 ${signed(metric.dd).replace('+','')}　波动率 ${metric.vol==null?'—':signed(metric.vol).replace('+','')}</div>
     <div class="pf-end"><button data-zoom="parts">收益贡献</button><button data-zoom="event">登记异动</button><button data-zoom="brief">加入简报 ↗</button></div>`}`
   if(!visible.includes(focus))focus=visible[0];cursor=clamp(cursor,start,start+n-1)
   if(newly||!pinned){
     const x=X(clamp(cursor,start,start+n-1)),y0=Y(lines[focus].arr[clamp(cursor,start,start+n-1)])
     const pad=Math.min(64,16+(R-L)/(n-1)/2)
     const left=clamp(x<W/2?x+pad:x-width-pad,4,W-width-4)
     const top=clamp(y0-dist.offsetHeight*.7,Math.min(0,H-dist.offsetHeight),Math.max(0,H-dist.offsetHeight))
     dist.style.left=left+'px';dist.style.top=top+'px'
     dist.style.transformOrigin=(x-left)+'px '+(y0-top)+'px'
   }else dist.style.left=clamp(parseFloat(dist.style.left),4,W-width-4)+'px'
   if(newly){dist.getBoundingClientRect();dist.classList.add('shown')}
   updateReadout()
 }
 function updateReadout(){
   if(!dist.classList.contains('shown'))return
   const i=highlight<0?focus:highlight,b=summaries[i]
   if(!b)return
   const l=lines[i],v=points(l)[cursor],unusual=v<b.lo||v>b.hi
   $('.ex-date').textContent=labels[cursor]
   for(const g of $$('[data-box]'))g.classList.toggle('hot',+g.dataset.box===i)
   $('.pf-info').innerHTML=`<div><b style="color:${l.color}">${esc(l.name)}</b><span>${unusual?'异常值':dd?'当日回撤':'当日收益'}　<strong>${signed(v,3)}</strong></span></div>
     <div class="pf-five">${['下须','Q1','中位数','Q3','上须'].map((key,k)=>`<span>${key}<b>${signed([b.lo,b.q1,b.mid,b.q3,b.hi][k],3)}</b></span>`).join('')}</div>`
 }
 function analysis(z){
   const data=interval(lines,start,n)
   const parts=lines.slice(1).map((l,i)=>l.name+' '+signed(data.parts[i]))
   if(z==='parts'){
     const open=!!$('.pf-info .pf-parts')
     if(open)return updateReadout()
     $('.pf-info').innerHTML=`<div class="pf-parts">${parts.map((s,i)=>`<span title="${esc(s)}">${esc(lines[i+1].name)}<b>${signed(data.parts[i])}</b></span>`).join('')}</div>`
     return
   }
   const i=focus,l=lines[i],v=points(l)[cursor],b=summaries[i]
   const memo=`${labels[start]} 至 ${labels[start+n-1]}（${n} 日），组合收益 ${signed(data.ret)}，最大回撤 ${data.dd.toFixed(2)}%，年化波动率 ${data.vol.toFixed(2)}%。${labels[cursor]} ${l.name}${dd?'回撤':'日收益率'} ${signed(v,3)}${v<b.lo||v>b.hi?'，超出箱线图正常范围':''}。区间中位数 ${signed(b.mid,3)}，异常观测 ${b.out.length} 次。`
   const detail=memo+' 收益贡献：'+parts.join('，')+'。'
   if(document.fullscreenElement===el){document.exitFullscreen().then(()=>onAction(z,{index:i,memo:detail.length<=400?detail:memo,day:labels[cursor]}));return}
   onAction(z,{index:i,memo:detail.length<=400?detail:memo,day:labels[cursor]})
 }
 function inspect(t){
   const g=t.closest('[data-box]')
   if(!g)return
   focus=highlight=+g.dataset.box
   if(t.hasAttribute('data-j'))cursor=+t.dataset.j
   showTip=false;mark()
 }
 dist.onpointerover=e=>{inspect(e.target)}
 dist.addEventListener('click',e=>{if(e.target.closest('[data-box]'))inspect(e.target)})
 dist.addEventListener('focusin',e=>inspect(e.target))
 dist.onpointerleave=()=>{highlight=-1;mark()}
 dist.onkeydown=e=>{if(e.target.hasAttribute('data-j')&&['Enter',' '].includes(e.key)){e.preventDefault();inspect(e.target)}}

 function mark(){
   cursor=clamp(cursor,start,start+n-1)
   const x=X(cursor)
   $('.ex-cross').innerHTML=line(x,12,x,H-32,'#928aa9',1,'4 4')+visible.map(i=>dot(x,Y(lines[i].arr[cursor]),(i===highlight?7:i===0?5.4:4.4)+(total-n)/total,lines[i].color)).join('')
   for(const curve of $$('[data-curve]'))curve.style.opacity=highlight<0||highlight===+curve.dataset.curve?1:.24
   updateReadout()
   tip.hidden=!showTip||dist.classList.contains('shown')||brushing
   if(tip.hidden)return
   tip.innerHTML=`<div><b>${labels[cursor]}</b><small>${dd?'回撤':'累计收益'}</small>${dd||comparison?'':'<small>当日贡献</small>'}</div>`+visible.map(i=>{
     const l=lines[i]
     return `<div class="${highlight===i?'ex-hot':''}"><span style="--series:${l.color}" class="ex-name">${esc(l.name)}</span><b>${signed(l.arr[cursor])}</b>${dd||comparison?'':`<span>${signed(l.daily[cursor]*l.weight/100,3)}</span>`}</div>`
   }).join('')
   tip.style.left=Math.max(0,x+tip.offsetWidth+20>W?x-tip.offsetWidth-12:x+12)+'px'
 }
 function zoom(target,u=.5,mouse=false){
   if(brushing)return
   const [a,b]=zoomWindow(total,start,n,u,target)
   if(b===n&&!anim){redraw();return}
   closed=false;moving=true
   if(!pinned)manual=false
   if(highlight>=0)focus=highlight
   cancelAnimationFrame(anim)
   const from=start,len=n,t0=performance.now()
   currentN=b;showTip=mouse;highlight=-1
   const frame=t=>{
     const k=reduced?1:1-Math.pow(1-clamp((t-t0)/180,0,1),3)
     n=Math.round(len+(b-len)*k);start=clamp(Math.round(from+(a-from)*k),0,total-n)
     cursor=start+Math.round(u*(n-1))
     moving=k<1;redraw()
     anim=k<1?requestAnimationFrame(frame):0
   }
   anim=requestAnimationFrame(frame)
 }
 main.addEventListener('wheel',e=>{
   if(e.target.closest('.ex-dist')&&e.target.closest('.pf-parts'))return
   if(brushing||e.ctrlKey||e.metaKey||Math.abs(e.deltaX)>Math.abs(e.deltaY)||!e.deltaY)return
   if((e.deltaY<0&&currentN<=20||e.deltaY>0&&currentN===total)&&!anim)return
   e.preventDefault()
   const delta=clamp(e.deltaY*(e.deltaMode?32:1),-160,160)
   zoom(currentN*Math.pow(2,delta/104),indexAt(e),true)
 },{passive:false})
 function locate(e){
   const u=indexAt(e)
   if(drag){
     if(drag.brush){
       const r=$('.pf-brush')
       r.hidden=false;r.style.left=(L+Math.min(u,drag.u)*(R-L))+'px'
       r.style.width=Math.abs(u-drag.u)*(R-L)+'px'
       return
     }
     const left=drag.track?Math.round(u*(total-1)-(n-1)/2):drag.start-Math.round((u-drag.u)*(n-1))
     start=clamp(left,0,total-n);showTip=false;redraw();return
   }
   cursor=start+Math.round(u*(n-1))
   const y=e.clientY-main.getBoundingClientRect().top
   let nearest=14;highlight=-1
   for(const i of visible){const d=Math.abs(Y(lines[i].arr[cursor])-y);if(d<nearest){nearest=d;highlight=i}}
   if(highlight>=0)focus=highlight
   showTip=true;mark()
 }
 for(const b of $$('[data-series]')){
    b.onpointerenter=()=>{if(!hidden.has(+b.dataset.series)){highlight=+b.dataset.series;mark()}}
    b.onpointerleave=()=>{highlight=-1;mark()}
 }
 for(const area of [main,track]){
   area.onpointerdown=e=>{
     if(e.button!==0||e.target.closest('.ex-dist'))return
     cancelAnimationFrame(anim);anim=0;moving=false;currentN=n
     area.setPointerCapture(e.pointerId);drag={u:indexAt(e),start,brush:brushing&&area===main,track:area===track}
     if(drag.track)locate(e);else{cursor=start+Math.round(indexAt(e)*(n-1));showTip=true;mark()}
   }
   area.onpointermove=e=>{if(!e.target.closest('.ex-dist')&&(area===main||drag)&&!anim)locate(e)}
   area.onpointerup=e=>{
     if(!drag)return
     if(drag.brush){
       const a=start+Math.round(drag.u*(n-1)),b=start+Math.round(indexAt(e)*(n-1))
       $('.pf-brush').hidden=true
       if(a!==b){start=Math.min(a,b);n=currentN=Math.abs(a-b)+1;cursor=b;manual=true;closed=brushing=false;focus=0}
     }
     drag=null;showTip=false;redraw()
   }
   area.onlostpointercapture=()=>{if(drag){drag=null;$('.pf-brush').hidden=true;redraw()}}
   area.onpointerleave=()=>{if(!drag){showTip=false;highlight=-1;mark()}}
   area.ondblclick=e=>{if(!e.target.closest('.ex-dist'))reset()}
 }
 function reset(){manual=pinned=brushing=false;closed=true;zoom(total)}
 main.onkeydown=e=>{
   if(e.key==='Escape'){closed=true;manual=pinned=brushing=false;redraw();return}
   if(e.target.closest('.ex-dist'))return
   if(['ArrowLeft','ArrowRight'].includes(e.key)){
      e.preventDefault();cursor+=e.key==='ArrowLeft'?-1:1;showTip=true;mark()
   }else if(['+','=','-','Home'].includes(e.key)){
      e.preventDefault();zoom(e.key==='Home'?total:n*(e.key==='-'?2:.5),(cursor-start)/(n-1))
   }
 }

 el.onfullscreenchange=()=>requestAnimationFrame(redraw)
 el.onclick=e=>{
   const t=e.target.closest('[data-series],[data-zoom],[data-j]')
   if(!t)return
   if(t.hasAttribute('data-j')){inspect(t);return}
   if(t.hasAttribute('data-zoom')){
      const z=t.dataset.zoom
      if(z==='full')return (document.fullscreenElement?document.exitFullscreen():el.requestFullscreen()).catch(()=>{})
      if(z==='brush'){brushing=!brushing;pinned=manual=false;closed=brushing;return redraw()}
      if(z==='pin'){pinned=!pinned;manual=true;t.textContent=pinned?'取消固定':'固定';t.setAttribute('aria-pressed',pinned);return}
      if(z==='close'||z==='box'&&dist.classList.contains('shown')){closed=true;manual=pinned=false;return redraw()}
      if(z==='box'){closed=brushing=false;manual=true;cursor=start+Math.floor(n/2);return redraw()}
      if(['brief','event','parts'].includes(z))return analysis(z)
      if(z==='reset')return reset()
      return zoom(n*(z==='in'?.5:2))
   }
    const i=+t.dataset.series
    if(hidden.has(i))hidden.delete(i)
    else if(hidden.size<lines.length-1)hidden.add(i)
    t.setAttribute('aria-pressed',!hidden.has(i));highlight=-1;showTip=false;redraw()
 }
 el.addEventListener('redraw',redraw)
 const id='ex-'+Math.random().toString(36).slice(2)
 queueMicrotask(()=>{const slot=document.getElementById(id);if(slot){slot.replaceWith(el);redraw()}})
 return `<div id="${id}"></div>`
}
