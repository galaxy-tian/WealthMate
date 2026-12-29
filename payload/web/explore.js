import {interval} from './analysis.mjs'
import {spreadOutliers,boxSummary,clamp,zoomWindow} from './distribution.mjs'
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
 const hidden=new Set()
 let moving=false,pinned=false,manual=false,closed=false,brushing=false,timer,focus=0,summaries={}
 const legend=lines.map((l,i)=>`<button type="button" data-series="${i}" aria-pressed="true" title="点击切换显示"><i style="background:${l.color}"></i><span>${esc(l.name)}</span><strong style="color:${dd?'inherit':l.ret>0?'var(--up)':'var(--down)'}">${dd?l.dd.toFixed(2)+'%':signed(l.ret)}</strong></button>`).join('')
 const el=document.createElement('section')
 el.className='ex-chart'
 el.innerHTML=`<div class="legend">${legend}</div>
 <div class="ex-tools"><span class="ex-window"></span><button data-zoom="unlock" hidden title="恢复鼠标跟随">已锁定日期 ×</button><span class="ex-hint"></span>
 <button type="button" data-zoom="brush" aria-pressed="false">区间分析</button><button type="button" data-zoom="box">收益分布</button><button type="button" data-zoom="out" title="缩小" aria-label="缩小">−</button><button type="button" data-zoom="in" title="放大" aria-label="放大">＋</button><button type="button" data-zoom="reset" title="还原全部" aria-label="还原全部">↺</button><button type="button" data-zoom="full" aria-label="切换全屏" title="切换全屏">⛶</button><button data-zoom="help" aria-label="图表操作说明" aria-expanded="false"></button>
 <div class="ex-guide" hidden><b>图表操作</b><p>滚轮缩放，拖动平移，双击还原。可用左右键逐日查看，单击折线图锁定日期，再次单击可恢复跟随。按 Esc 关闭。</p><p>图例指标对应整个观察期。缩放只改变可视区间，折线保留原起点。${dd?'回撤按观察期内截至当日的最高净值计算。':'箱线图统计可视区间内各日收益率。'}</p><p>菱形表示所选日。箱体覆盖第 25 至第 75 百分位，中线为中位数。圆点是超出 1.5 倍四分位距界限的离群值。点击可定位日期，带圆心的点可连续点击切换邻近观测。</p>${comparison?'':'<p>固定后查看组合在所选区间内重新计算的收益、最大回撤和年化波动率。</p>'}</div></div>
 <div class="ex-main" tabindex="0" role="group" aria-label="组合趋势。加减号缩放，左右键移动，Home 还原"><svg class="ex-trend"></svg><div class="ex-tooltip" hidden></div><div class="pf-brush" hidden></div>
 <div class="ex-dist" role="group" hidden></div></div><div class="ex-track" title="点击或拖动定位"></div>`
 const $=s=>el.querySelector(s),$$=s=>el.querySelectorAll(s)
 const main=$('.ex-main'),tip=$('.ex-tooltip'),graph=$('.ex-trend'),track=$('.ex-track'),dist=$('.ex-dist')
 let W,H,L,R,X,Y,visible
 const indexAt=e=>clamp((e.clientX-main.getBoundingClientRect().left-L)/(R-L),0,1)
 const windowText=()=>(n===total?'观察期':'可视区间')+'　'+labels[start]+' — '+labels[start+n-1]+'　·　'+n+' 日'
 const points=l=>dd?l.arr:l.daily
 const reduced=matchMedia('(prefers-reduced-motion: reduce)')
 function redraw(){
    if(!el.isConnected||!main.clientWidth)return
    W=main.clientWidth
    const narrow=W<840
    layout=pinned?(narrow?'compactDock':'dock'):(W<820&&openPanel()?'compactDock':'float')
    panelWidth=Math.min(W-4,pinned?clamp(Math.round(W*.4),456,548):layout==='float'?Math.min(448,W/2-64):448)
    main.classList.toggle('dock',layout==='dock')
    main.classList.toggle('stack',layout==='compactDock')
    main.classList.toggle('fixed',pinned)
    H=layout==='compactDock'?Math.round(Math.min(288,Math.max(200,innerHeight*.30))):main.clientHeight
    L=W<600?42:56;R=layout==='dock'?W-panelWidth-28:W-12
    graph.style.height=H+'px'
    if(layout==='compactDock')main.style.setProperty('--top',H+'px')
    else main.style.removeProperty('--top')
    visible=lines.map((l,i)=>i).filter(i=>!hidden.has(i))
    $('.ex-window').textContent=windowText()
    $('[data-zoom=in]').disabled=n<=20
    $('[data-zoom=out]').disabled=n>=total
    $('[data-zoom=box]').textContent=dd?'回撤分布':'收益分布'
    $('[data-zoom=brush]').setAttribute('aria-pressed',brushing)
    $('.ex-hint').textContent=brushing?'横向拖选至少 2 个观测日':''
    const all=visible.flatMap(i=>lines[i].arr.slice(start,start+n))
    const axis=ticks(Math.min(0,...all),Math.max(0,...all),5)
    X=j=>L+(R-L)*(j-start)/(n-1)
    Y=v=>16+(H-48)*(axis.max-v)/(axis.max-axis.min)
    const num=Math.max(2,Math.min(12,Math.floor((R-L)/108)))
    let html=axis.values.map(v=>line(L,Y(v),R,Y(v),Math.abs(v)<1e-7?'#b8b6c9':'#ecebf2')+label(L-8,Y(v)+4,fmt(v)+'%','end')).join('')
    for(let i=0;i<num;i++){
      const j=start+Math.round(i*(n-1)/(num-1))
      html+=label(X(j),H-8,labels[j].slice(R-L<540?5:0),i===0?'start':i===num-1?'end':'middle').replace('<text ','<text data-date="" ')
    }
    for(const i of [...visible].reverse()){
      const l=lines[i],data=l.arr.slice(start,start+n),d=path(data,k=>X(start+k),Y)
      if(!i&&!comparison)html+=`<defs><linearGradient id="wmRangeFill" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="${l.color}" stop-opacity=".08"/><stop offset="1" stop-color="${l.color}" stop-opacity="0"/></linearGradient></defs><path d="${d} L${R} ${H-32} L${L} ${H-32} Z" fill="url(#wmRangeFill)"/>`
      html+=`<g data-curve="${i}"><path d="${d}" stroke="${l.color}" stroke-width="${comparison?2:i?1.5:2.8}" stroke-linecap="round" stroke-linejoin="round" fill="none"/>`
      if(n<=60&&!moving)html+=data.map((v,k)=>dot(X(start+k),Y(v),n<=32?3.2:2.3,l.color)).join('')
      html+='</g>'
    }
    graph.innerHTML=html+'<g class="ex-cross" pointer-events="none"></g>'
    const base=lines[visible[0]].arr,low=Math.min(...base),high=Math.max(...base),x=i=>L+i*(R-L)/(total-1)
    track.innerHTML=`<svg><path d="${path(base,x,v=>23-18*(v-low)/(high-low||1))}" stroke="#a79cc6" fill="none"/><rect x="${x(start)}" width="${x(start+n-1)-x(start)}" y="1" height="26" fill="#6741bf" fill-opacity=".08" stroke="#a990df"/>${[start,start+n-1].map(j=>line(x(j),4,x(j),24,'#6037b0',3)).join('')}</svg>`
    refreshPanel()
    if(layout==='compactDock'&&isShown())main.style.setProperty('--bottom',dist.offsetHeight+8+'px')
    mark()
 }
 // The visible sample, highlighted date and portfolio observation period are independent.
 let locked=false,guardPoint=null,coords={},panelWidth,partsOpen=false,layout='float',lastFocus=-1,lastCursor=-1,marker,anchorSide=''
 const openPanel=()=>!brushing&&!closed&&(pinned||manual||n<=40)
 const isShown=()=>dist.classList.contains('shown')
 const icons={
  pin:'M8 3h8l-1 3v5l3 3v1H6v-1l3-3V6zM12 15v6',
  close:'M5 5l14 14M19 5 5 19',help:'M21 12a9 9 0 1 1-18 0 9 9 0 1 1 18 0M9.6 9a2.5 2.5 0 1 1 4 2c-1.2.9-1.6 1.1-1.6 2.3M12 16.3v.2',
  in:'M5 12h14M12 5v14',out:'M5 12h14',reset:'M4 11a8 8 0 1 1 2 6M4 4v7h7',full:'M9 4H4v5M15 4h5v5M4 15v5h5M20 15v5h-5'
 }
 function icon(key){return `<svg viewBox="0 0 24 24" aria-hidden="true"><path d="${icons[key]}" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"/></svg>`}
 for(const k of ['in','out','reset','full','help'])$('[data-zoom='+k+']').innerHTML=icon(k)
 function hidePanel(){
   if(dist.hidden||!isShown())return
   dist.classList.remove('shown');dist.inert=true
   clearTimeout(timer)
   timer=setTimeout(()=>{if(!isShown())dist.hidden=true},reduced.matches?0:150)
 }
 function refreshPanel(){
   const active=openPanel()
   $('[data-zoom=box]').setAttribute('aria-pressed',active)
   if(!active||(!pinned&&(drag||moving))){hidePanel();return}
   // During zoom/drag, retain the pinned layout until the new sample settles.
   if(pinned&&(drag||moving)){dist.classList.add('pending');return}
   dist.classList.remove('pending')
   boxes()
 }
 function placeLight(x,y0,force=false){
   if(layout!=='float')return
   const pad=Math.max(52,Math.min(76,(R-L)/(n-1)/2+16)),side=x<W/2?'right':'left'
   const left=clamp(side==='right'?x+pad:x-panelWidth-pad,4,W-panelWidth-4)
   const top=clamp(y0-dist.offsetHeight*.64,4,Math.max(4,H-36-Math.max(300,dist.offsetHeight)))
   if(force||!anchorSide){
     anchorSide=side
     dist.style.left=left+'px'; dist.style.top=top+'px'
     dist.style.transformOrigin=(x-left)+'px '+(y0-top)+'px'
   }
 }
 function boxes(){
   const fresh=!isShown()
   clearTimeout(timer)
   dist.inert=false;dist.hidden=false
   dist.classList.toggle('expanded',pinned)
   dist.classList.toggle('fresh',fresh)
   dist.setAttribute('aria-label',(dd?'回撤分布':'日收益率分布')+(pinned?'，已固定':'，轻览'))
   if(!visible.includes(focus))focus=visible[0]
   if(!visible.includes(highlight))highlight=-1
   cursor=clamp(cursor,start,start+n-1)
   const width=panelWidth,w=width-(width<400?26:34),h=pinned?148:134
   dist.style.width=width+'px'
   const vals=visible.flatMap(i=>points(lines[i]).slice(start,start+n))
   const axis=ticks(Math.min(...vals,0),Math.max(...vals,0),4)
   const y=v=>10+(h-38)*(axis.max-v)/(axis.max-axis.min)
   const left=46,gap=(w-left-2)/visible.length
   let html=axis.values.map(v=>line(left,y(v),w,y(v),Math.abs(v)<1e-8?'#b5b2c8':'#efedf5')+label(left-6,y(v)+4,fmt(v)+'%','end')).join('')
   summaries={};coords={}
   for(const [j,i] of visible.entries()){
     const l=lines[i],c=l.color,data=points(l).slice(start,start+n)
     const b=summaries[i]=boxSummary(data),{lo,q1,mid,q3,hi,out}=b
     const x=left+gap*(j+.5),bw=Math.min(28,gap*.48)
     coords[i]={x,y}
     const cap=v=>line(x-bw*.29,y(v),x+bw*.29,y(v),c,1.5)
     const short=l.name.replace(/^富伴\s*·\s*/,'')
     const maxChars=Math.max(2,Math.floor(gap/12))
     const name=!comparison&&!i?'组合':comparison?(short.length>maxChars?short.slice(0,maxChars-1)+'…':short):(gap<40?'#'+i:l.code||short.slice(0,maxChars))
     html+=`<g data-box="${i}" tabindex="0" role="group" aria-label="${esc(l.name)}，中位数 ${signed(mid,3)}" style="--c:${c}">
       <rect class="pf-hit" x="${x-gap/2}" width="${gap}" y="0" height="${h}" fill="transparent"/>
       <g class="pf-body" style="transform-origin:${x}px ${y(mid)}px;animation-delay:${j*16}ms">
       ${line(x,y(lo),x,y(q1),c,1.4)+line(x,y(q3),x,y(hi),c,1.4)+cap(lo)+cap(hi)}
       <rect x="${x-bw/2}" y="${y(q3)}" width="${bw}" height="${Math.max(1,y(q1)-y(q3))}" fill="${c}" fill-opacity=".14" stroke="${c}" stroke-width="1.5"/>
       ${line(x-bw/2,y(mid),x+bw/2,y(mid),c,2.4)}
       </g>
       ${label(x,h-6,esc(name))}
       ${spreadOutliers(out,y,gap).map(d=>{
         const o=d.items[0],size=d.items.length
         const hint=size>1?' · '+size+' 个相邻观测，重复点击切换日期':''
         return `<circle class="ex-out" data-j="${start+o.i}" data-days="${d.items.map(r=>r.i+start).join(',')}" tabindex="0" role="button" aria-label="定位 ${labels[start+o.i]} ${signed(o.v,3)}${hint}" cx="${x+d.x}" cy="${d.y}" r="3.6" fill="white" stroke="${c}" stroke-width="1.6"><title>${labels[start+o.i]}  ${signed(o.v,3)}${hint}</title></circle>`+
         (size>1?`<circle cx="${x+d.x}" cy="${d.y}" r="1.4" fill="${c}" pointer-events="none"/>`:'')
       }).join('')}</g>`
   }
   const metric=interval(lines,start,n),pinTitle=pinned?'取消固定，恢复轻览':'固定并展开分析'
   const mVol=metric.vol==null?'—':signed(metric.vol).replace('+','')
   const summary=`<div class="pf-sum"><div>组合区间表现 <span>· ${n} 个观测日</span></div>
    <div class="pf-stats"><span>区间收益率<b>${signed(metric.ret)}</b></span><span>最大回撤<b>${signed(metric.dd).replace('+','')}</b></span><span>年化波动率<b>${mVol}</b></span></div></div>`
   dist.innerHTML=`<div class="pf-cap"><h3>${dd?'每日回撤分布':'日收益率分布'}</h3>
     <button data-zoom="pin" title="${pinTitle}" aria-label="${pinTitle}" aria-pressed="${pinned}">${icon('pin')}<span>${pinned?'已固定':'固定展开'}</span></button><button data-zoom="close" aria-label="关闭分布" title="关闭分布">${icon('close')}</button></div>
     <div class="pf-sub">${labels[start]} — ${labels[start+n-1]}　·　${n} 日${n<20?'　短区间':''}</div>
     <svg class="pf-boxes" viewBox="0 0 ${w} ${h}" role="group" aria-label="箱体表示中间 50% 样本，菱形为所选日，空心点为离群值">${html}
     <g class="pf-marker" aria-hidden="true"><path d="M0 -6.5 L6.5 0 0 6.5 -6.5 0 Z" stroke="white" stroke-width="1.6"/></g></svg>
     <div class="pf-info"><div class="pf-ident"><b></b><span class="pf-at"><i></i><time class="ex-date"></time> <span class="pf-kind"></span> <strong></strong></span></div>
     <div class="pf-five"></div></div>
     ${!pinned?'':comparison?'<div class="pf-note">菱形为所选日，空心圆为离群值。按左右键切换日期。</div>':summary+`
     <div class="pf-end"><button data-zoom="parts" aria-pressed="false">收益贡献</button><button data-zoom="event">登记异动</button><button data-zoom="brief">加入简报 ↗</button></div>`}`
   lastFocus=lastCursor=-1;marker=$('.pf-marker')
   if(layout==='float')placeLight(X(cursor),Y(lines[focus].arr[cursor]),true)
   else{
     anchorSide=''
     dist.style.left=(layout==='dock'?W-width:Math.max(0,(W-width)/2))+'px'
     dist.style.top=(layout==='dock'?0:H+4)+'px'
     dist.style.transformOrigin='center'
   }
   if(fresh){dist.getBoundingClientRect();dist.classList.add('shown')}
   updateReadout()
   if(partsOpen&&pinned)renderParts(metric)
 }
 function updateReadout(){
   if(!isShown()||moving||drag)return
   const i=highlight<0?focus:highlight,b=summaries[i]
   if(!b||(i===lastFocus&&cursor===lastCursor))return
   const l=lines[i],v=points(l)[cursor],unusual=v<b.lo||v>b.hi
   const {x,y}=coords[i]
   marker.style.fill=l.color;marker.style.transform=`translate(${x}px,${y(v)}px)`
   marker.dataset.seriesIndex=i;marker.dataset.date=labels[cursor];marker.dataset.value=v
   $('.ex-date').textContent=labels[cursor]
   $('.pf-kind').textContent=dd?'回撤':'日收益'
   $('.pf-at').style.setProperty('--accent',l.color)
   $('.pf-at strong').textContent=signed(v,3)
   $('.pf-at').classList.toggle('unusual',unusual)
   $('.pf-at').title=unusual?'所选日为离群值':'菱形标记所选日'
   if(lastFocus!==i){
     for(const g of $$('[data-box]'))g.classList.toggle('hot',+g.dataset.box===i)
     const name=$('.pf-ident b')
     name.style.color=l.color;name.textContent=l.name;name.title=l.name
     $('.pf-five').innerHTML=['下须','Q1','中位数','Q3','上须'].map((key,k)=>`<span>${key}<b>${signed([b.lo,b.q1,b.mid,b.q3,b.hi][k],3)}</b></span>`).join('')
   }
   if(lastCursor<0)marker.getBoundingClientRect()
   marker.classList.add('ready')
   lastFocus=i;lastCursor=cursor
 }
 function renderParts(data){
    const btn=$('[data-zoom=parts]')
    if(!btn)return
    const block=$('.pf-info')
    btn.setAttribute('aria-pressed',partsOpen)
    btn.textContent=partsOpen?'返回分布统计':'收益贡献'
    block.querySelector('.pf-parts')?.remove()
    block.classList.toggle('parts-open',partsOpen)
    if(partsOpen)block.insertAdjacentHTML('beforeend',`<div class="pf-parts">${lines.slice(1).map((l,i)=>`<span><span title="${esc(l.name)}">${esc(l.name)}</span><b>${signed(data.parts[i])}</b></span>`).join('')}</div>`)
    if(layout==='compactDock')main.style.setProperty('--bottom',dist.offsetHeight+8+'px')
 }
 function transitionMode(next,keyboard,event){
   guardPoint=keyboard?null:[event.clientX,event.clientY]
   const old=dist.getBoundingClientRect(),oldR=R
   pinned=next;manual=true;partsOpen=false;showTip=false
   redraw()
   if(!reduced.matches&&isShown()){
     const rect=dist.getBoundingClientRect()
     const x=old.x+old.width/2-rect.x-rect.width/2,y=old.y+old.height/2-rect.y-rect.height/2
     dist.style.transformOrigin='center'
     dist.animate([{transform:`translate(${x}px,${y}px) scale(${old.width/rect.width},${old.height/rect.height})`},{transform:'none'}],{duration:250,easing:'cubic-bezier(.18,.75,.24,1)'})
     if(oldR!==R){
       graph.style.transformOrigin=L+'px center'
       graph.animate([{transform:'scaleX('+((oldR-L)/(R-L))+')'},{transform:'none'}],{duration:240,easing:'cubic-bezier(.18,.75,.24,1)'})
     }
   }
   if(keyboard)$('[data-zoom=pin]').focus({preventScroll:true})
 }
 function analysis(z){
   if(moving||drag||!pinned)return
   const data=interval(lines,start,n)
   const parts=lines.slice(1).map((l,i)=>l.name+' '+signed(data.parts[i]))
   if(z==='parts'){partsOpen=!partsOpen;renderParts(data);return}
   const i=focus,l=lines[i],v=points(l)[cursor],b=summaries[i]
   const memo=`${labels[start]} 至 ${labels[start+n-1]}（${n} 个观测日），组合区间收益率 ${signed(data.ret)}，最大回撤 ${data.dd.toFixed(2)}%，年化波动率 ${data.vol.toFixed(2)}%。${labels[cursor]} ${l.name}${dd?'观察期内当日回撤':'日收益率'} ${signed(v,3)}${v<b.lo||v>b.hi?'，为区间离群值':''}。区间中位数 ${signed(b.mid,3)}，离群观测 ${b.out.length} 次。`
   const detail=memo+' 收益贡献：'+parts.join('，')+'。'
   if(document.fullscreenElement===el){document.exitFullscreen().then(()=>onAction(z,{index:i,memo:detail.length<=400?detail:memo,day:labels[cursor]}));return}
   onAction(z,{index:i,memo:detail.length<=400?detail:memo,day:labels[cursor]})
 }
 function inspect(t){
   const g=t.closest('[data-box]')
   if(!g||moving||drag)return
   focus=highlight=+g.dataset.box
   if(t.hasAttribute('data-j'))cursor=+t.dataset.j
   showTip=false;mark()
   if(t.hasAttribute('data-j')&&layout==='float'&&t.matches(':focus-visible')){
      const x=X(cursor),y=Y(lines[focus].arr[cursor])
      if(x>dist.offsetLeft-10&&x<dist.offsetLeft+panelWidth+10)placeLight(x,y,true)
   }
 }
 dist.onpointermove=e=>{
   const g=e.target.closest('[data-box]')
   if(g&&highlight!==+g.dataset.box&&(!guardPoint||Math.abs(e.clientX-guardPoint[0])+Math.abs(e.clientY-guardPoint[1])>3))inspect(g)
 }
 function selectDot(t){
   if(!t.closest('[data-box]'))return
   if(!t.hasAttribute('data-j'))return inspect(t)
   const days=t.dataset.days.split(',').map(Number)
   const index=t.dataset.seen===String(cursor)&&focus===+t.parentElement.dataset.box?(days.indexOf(cursor)+1)%days.length:0
   const j=days[index]
   t.dataset.seen=t.dataset.j=String(j)
   const hint=days.length>1?' · '+(index+1)+' / '+days.length+'，再次点击切换日期':''
   const text=labels[j]+' '+signed(points(lines[+t.parentElement.dataset.box])[j],3)+hint
   t.setAttribute('aria-label','定位 '+text)
   t.querySelector('title').textContent=text
   locked=true
   inspect(t)
   if(layout==='float'&&X(cursor)>dist.offsetLeft-8&&X(cursor)<dist.offsetLeft+panelWidth+8)placeLight(X(cursor),Y(lines[focus].arr[cursor]),true)
 }
 dist.addEventListener('click',e=>selectDot(e.target))
 dist.addEventListener('focusin',e=>inspect(e.target))
 dist.onpointerleave=()=>{highlight=-1;guardPoint=null;mark()}
 dist.onkeydown=e=>{if(e.target.hasAttribute('data-j')&&['Enter',' '].includes(e.key)){e.preventDefault();selectDot(e.target)}}

 function mark(){
   cursor=clamp(cursor,start,start+n-1)
   $('[data-zoom=unlock]').hidden=!locked||!isShown()
   const x=X(cursor)
   const on=isShown()&&!moving&&!drag,hot=highlight>=0?highlight:on?focus:-1
   const at=clamp(x,L+42,R-42)
   const date=on?`<rect x="${at-41}" y="${H-26}" width="82" height="22" fill="#4f319d" rx="2"/><text style="fill:white;font-size:11px" x="${at}" y="${H-11}" text-anchor="middle">${labels[cursor]}</text>`:''
   graph.querySelectorAll('text[data-date]').forEach(t=>t.style.opacity=on&&Math.abs(+t.getAttribute('x')-at)<114?0:1)
   $('.ex-cross').innerHTML=line(x,12,x,H-32,'#928aa9',1,'4 4')+visible.filter(i=>i!==hot).map(i=>dot(x,Y(lines[i].arr[cursor]),hot<0?4.4:3,lines[i].color,hot<0?'':'opacity=".5"')).join('')+
    (hot>=0?dot(x,Y(lines[hot].arr[cursor]),9,lines[hot].color,'opacity=".16"')+dot(x,Y(lines[hot].arr[cursor]),5.6,lines[hot].color):'')+date
   for(const curve of $$('[data-curve]')){
     const match=hot===+curve.dataset.curve
     curve.classList.toggle('selected',match)
     curve.style.opacity=hot<0||match?1:.34
   }
   for(const btn of $$('[data-series]'))btn.classList.toggle('linked',hot===+btn.dataset.series)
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
   locked=false
   const [a,b]=zoomWindow(total,start,n,u,target)
   if(b===n&&!anim){redraw();return}
   closed=false;moving=true
   if(!pinned)manual=false
   if(highlight>=0)focus=highlight
   cancelAnimationFrame(anim)
   const from=start,len=n,t0=performance.now()
   currentN=b;showTip=mouse;highlight=-1
   const frame=t=>{
     const k=reduced.matches?1:1-Math.pow(1-clamp((t-t0)/180,0,1),3)
     n=Math.round(len+(b-len)*k);start=clamp(Math.round(from+(a-from)*k),0,total-n)
     cursor=start+Math.round(u*(n-1))
     moving=k<1;redraw()
     anim=k<1?requestAnimationFrame(frame):0
   }
   anim=requestAnimationFrame(frame)
 }
 main.addEventListener('wheel',e=>{
   if(e.target.closest('.ex-dist'))return
   if(brushing||e.ctrlKey||e.metaKey||Math.abs(e.deltaX)>Math.abs(e.deltaY)||!e.deltaY)return
   if((e.deltaY<0&&currentN<=20||e.deltaY>0&&currentN===total)&&!anim)return
   e.preventDefault()
   const delta=clamp(e.deltaY*(e.deltaMode?32:1),-160,160)
   zoom(currentN*Math.pow(2,delta/104),indexAt(e),true)
 },{passive:false})
 function locate(e){
   const u=indexAt(e)
   if(drag){
     if(!drag.track&&!drag.brush&&Math.abs((u-drag.u)*(R-L))<3&&!drag.moved)return
     drag.moved=true;locked=false
     if(drag.brush){
       const r=$('.pf-brush')
       r.hidden=false;r.style.left=(L+Math.min(u,drag.u)*(R-L))+'px'
       r.style.width=Math.abs(u-drag.u)*(R-L)+'px'
       return
     }
     const left=drag.track?Math.round(u*(total-1)-(n-1)/2):drag.start-Math.round((u-drag.u)*(n-1))
     start=clamp(left,0,total-n);showTip=false;redraw();return
   }
   if(locked)return
   cursor=start+Math.round(u*(n-1))
   const y=e.clientY-main.getBoundingClientRect().top
   let nearest=14;highlight=-1
   const uDay=start+u*(n-1),j=Math.floor(uDay),k=Math.min(start+n-1,j+1),mix=uDay-j
   for(const i of visible){
     const series=lines[i].arr
     const d=Math.abs(Y(series[j]*(1-mix)+series[k]*mix)-y)
     if(d<nearest){nearest=d;highlight=i}
   }
   if(highlight>=0)focus=highlight
   showTip=true;mark()
 }
 for(const b of $$('[data-series]')){
    b.onpointerenter=()=>{if(!hidden.has(+b.dataset.series)){highlight=+b.dataset.series;mark()}}
    b.onpointerleave=()=>{highlight=-1;mark()}
 }
 for(const area of [main,track]){
   area.onpointerdown=e=>{
     if(e.button!==0||e.target.closest('.ex-dist')||area===main&&e.clientY>main.getBoundingClientRect().top+H)return
     cancelAnimationFrame(anim);anim=0;moving=false;currentN=n
     area.setPointerCapture(e.pointerId);drag={u:indexAt(e),start,brush:brushing&&area===main,track:area===track}
     if(drag.track)locate(e)
   }
   area.onpointermove=e=>{if(!e.target.closest('.ex-dist')&&(area===main||drag)&&!anim&&!e.target.closest('.ex-guide'))locate(e)}
   area.onpointerup=e=>{
     if(!drag)return
     if(drag.brush){
       const a=start+Math.round(drag.u*(n-1)),b=start+Math.round(indexAt(e)*(n-1))
       $('.pf-brush').hidden=true
       if(a!==b){start=Math.min(a,b);n=currentN=Math.abs(a-b)+1;cursor=b;manual=true;closed=brushing=false;focus=0}
     }
     if(!drag.moved&&!drag.brush&&!drag.track&&isShown()){
       const release=locked
       locked=false;drag=null;locate(e);locked=!release;mark();return
     }
     drag=null;showTip=false;redraw()
   }
   area.onlostpointercapture=()=>{if(drag){drag=null;$('.pf-brush').hidden=true;redraw()}}
   area.onpointerleave=()=>{if(!drag){showTip=false;highlight=-1;mark()}}
   area.ondblclick=e=>{if(!e.target.closest('.ex-dist'))reset()}
 }
 function reset(){manual=pinned=brushing=partsOpen=false;closed=true;focus=visible[0];zoom(total)}
 main.onkeydown=e=>{
   if(e.key==='Escape'){closed=true;locked=manual=pinned=brushing=partsOpen=false;redraw();return}
   if(e.target.closest('.ex-dist')&&!['ArrowRight','ArrowLeft'].includes(e.key))return
   if(['ArrowLeft','ArrowRight'].includes(e.key)){
      e.preventDefault();cursor+=e.key==='ArrowLeft'?-1:1;showTip=true;mark()
      if(isShown()&&layout==='float'&&X(cursor)>dist.offsetLeft-8&&X(cursor)<dist.offsetLeft+panelWidth+8)placeLight(X(cursor),Y(lines[focus].arr[cursor]),true)
   }else if(['+','=','-','Home'].includes(e.key)){
      e.preventDefault();if(e.key==='Home')return reset();zoom(n*(e.key==='-'?2:.5),(cursor-start)/(n-1))
   }
 }

 function guide(show){
   $('.ex-guide').hidden=!show;$('[data-zoom=help]').setAttribute('aria-expanded',show)
 }
 el.addEventListener('pointerdown',e=>{if(!e.target.closest('.ex-guide,[data-zoom=help]'))guide(false)})
 el.addEventListener('focusout',e=>{if(!e.relatedTarget?.closest('.ex-guide,[data-zoom=help]'))guide(false)})
 el.addEventListener('keydown',e=>{if(e.key==='Escape')guide(false)})
 el.onfullscreenchange=()=>requestAnimationFrame(redraw)
 el.onclick=e=>{
   const t=e.target.closest('[data-series],[data-zoom],[data-j]')
   if(!t)return
   if(t.hasAttribute('data-j'))return
   if(t.hasAttribute('data-zoom')){
      const z=t.dataset.zoom
      if(z==='unlock'){locked=false;mark();return}
      if(z==='help')return guide($('.ex-guide').hidden)
      if(z==='full')return (document.fullscreenElement?document.exitFullscreen():el.requestFullscreen()).catch(()=>{})
      if(z==='brush'){locked=false;brushing=!brushing;pinned=manual=partsOpen=false;closed=brushing;return redraw()}
      if(z==='pin')return transitionMode(!pinned,e.detail===0,e)
      if(z==='close'||z==='box'&&dist.classList.contains('shown')){closed=true;locked=manual=pinned=partsOpen=false;highlight=-1;return redraw()}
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
