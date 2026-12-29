import {boxSummary,zoomWindow} from '../web/distribution.mjs'
import assert from 'node:assert/strict'
assert.equal(boxSummary([]),null)
assert.equal(boxSummary([0,NaN]),null)
assert.deepEqual(boxSummary([0,0,0,0]),{lo:0,hi:0,q1:0,q3:0,mid:0,out:[]})
assert.deepEqual(boxSummary([2,4,0,1,3,18]),{lo:0,hi:4,q1:1.25,q3:3.75,mid:2.5,out:[{i:5,v:18}]})
const duplicate=boxSummary([-9,1,1,2,2,2,3,4,12,12])
assert.deepEqual(duplicate.out.map(r=>r.i),[0,8,9])
for(const total of [63,126,252])for(const fraction of [0,.1,.46,.5,.75,1]){
 const [a,n]=zoomWindow(total,0,total,fraction,18)
 assert.equal(n,20)
 assert.ok(Math.abs((total-1)*fraction-a-(n-1)*fraction)<=.500001)
 assert.deepEqual(zoomWindow(total,a,n,fraction,999),[0,total])
}
console.log('PASS V5.1 chart / quartiles, whiskers, repeated outliers, anchored zoom, reset and empty inputs')
