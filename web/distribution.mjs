// Inclusive linearly interpolated quartiles; whiskers end at observed values.
export function boxSummary(values){
 if(!values.length||values.some(n=>!Number.isFinite(n)))return null
 const s=values.slice().sort((a,b)=>a-b)
 const quant=p=>{const k=(s.length-1)*p,i=Math.floor(k);return s[i]+(s[Math.ceil(k)]-s[i])*(k-i)}
 const q1=quant(.25),mid=quant(.5),q3=quant(.75),span=1.5*(q3-q1)
 const lo=s.find(v=>v>=q1-span),hi=s.findLast(v=>v<=q3+span)
 return {lo,q1,mid,q3,hi,out:values.flatMap((v,i)=>v<lo||v>hi?[{v,i}]:[])}
}
export const clamp=(v,a,b)=>Math.min(b,Math.max(a,v))
export function zoomWindow(total,start,n,fraction,target){
 const count=clamp(Math.round(target),Math.min(total,20),total)
 return [clamp(Math.round(start+(n-count)*fraction),0,total-count),count]
}
