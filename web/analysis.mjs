// Returns and inputs in percentage points. Attribute gains to opening wealth.
export function interval(lines,start,n) {
 const daily=lines[0].daily.slice(start,start+n)
 const parts=lines.slice(1).map(()=>0)
 let wealth=1,peak=1,dd=0
 daily.forEach((v,j)=>{
   parts.forEach((_,i)=>{parts[i]+=wealth*lines[i+1].daily[start+j]*lines[i+1].weight/100})
   wealth*=1+v/100;peak=Math.max(peak,wealth);dd=Math.max(dd,100*(1-wealth/peak))
 })
 const mean=daily.reduce((s,r)=>s+r,0)/n
 const vol=n>1?Math.sqrt(252*daily.reduce((s,r)=>s+(r-mean)**2,0)/(n-1)):null
 return {parts,ret:100*(wealth-1),dd,vol,annual:100*(wealth**(252/n)-1),sharpe:vol>1e-10?252*mean/vol:null}
}
export const overlap=(p,q,share)=>p.ids.reduce((s,id,i)=>{
 const j=q.ids.indexOf(id)
 return s+(j<0?0:Math.min(share(p,i),share(q,j)))
},0)
