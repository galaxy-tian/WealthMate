import assert from 'node:assert/strict'
import {spreadOutliers,boxSummary,zoomWindow} from '../web/distribution.mjs'
import {interval} from '../web/analysis.mjs'
const all=[...Array(140).fill(0),...Array.from({length:24},(_,j)=>-4+(j%3)*.02),6,10,11,15]
const out=boxSummary(all).out
assert.equal(out.length,28)
for(const width of [36,48,64,88,160]){
 const layout=spreadOutliers(out,v=>v*3,width)
 assert.deepEqual(layout.flatMap(d=>d.items.map(x=>x.i)).sort((a,b)=>a-b),out.map(x=>x.i))
 for(const [i,d] of layout.entries()){
   assert.equal(d.y,d.items[0].v*3)
   assert(Math.abs(d.x)+5<width/2)
   for(const e of layout.slice(0,i))assert(Math.hypot(d.x-e.x,d.y-e.y)>=11)
 }
}
assert.deepEqual(spreadOutliers([],v=>v,50),[])
const a=[1,0,-4,5,9,8],b=[-2,0,4,0,-1,-1]
const lines=[{daily:a.map((r,i)=>r*.3+b[i]*.7)},{daily:a,weight:30},{daily:b,weight:70}]
for(let s=0;s<5;s++)for(let n=2;n<=6-s;n++){
 const sample=interval(lines,s,n)
 const expected=(lines[0].daily.slice(s,s+n).reduce((v,r)=>v*(1+r/100),1)-1)*100
 assert(Math.abs(sample.ret-expected)<1e-9)
 assert(Math.abs(sample.parts.reduce((x,y)=>x+y,0)-expected)<1e-9)
}
assert.equal(interval(lines,1,2).dd,0)
for(const total of [63,126,252])for(let i=0;i<=100;i++){
 const anchor=i/100
 let start=0,n=total
 for(const target of [55,40,23,20,36,60,total]){
    const pos=start+anchor*(n-1)
    ;[start,n]=zoomWindow(total,start,n,anchor,target)
    assert(start>=0&&start+n<=total)
    if(start>0&&start+n<total)assert(Math.abs(start+(n-1)*anchor-pos)<=.500001)
 }
 assert.equal(n,total)
}
console.log('PASS layout, repeated outliers, weighted interval compounding, contributions and zoom boundaries')
