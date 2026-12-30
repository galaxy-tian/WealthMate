import assert from 'node:assert/strict'
import {portfolioRisk} from '../web/portfolio-risk.mjs'
import {interval} from '../web/analysis.mjs'

const close=(x,y)=>assert(Math.abs(x-y)<1e-9,`${x} versus ${y}`)
const check=(a,b,weight=50)=>portfolioRisk([{r:a,weight},{r:b,weight:100-weight}],4)
const x=[1,2,-1,-2],y=x.map(v=>-v),zero=[0,0,0,0]
const equal=check(x,x,20)
close(equal.rows[0].contribution,20)
close(equal.rows[1].contribution,80)
close(equal.correlations[0][1],1)
close(equal.vol,interval([{daily:x}],0,4).vol)

// A hedge can give one leg a negative contribution and the other over 100%.
const hedge=check(x,y,75)
close(hedge.rows[0].contribution,150)
close(hedge.rows[1].contribution,-50)
close(hedge.highest.value,-1)
close(hedge.correlations[1][0],hedge.correlations[0][1])
close(hedge.vol,equal.vol*.5)
const neutral=check(x,y)
assert.equal(neutral.vol,0)
assert(neutral.rows.every(f=>f.contribution===null))
const cash=check(zero,x)
assert.equal(cash.highest,null)
assert.deepEqual(cash.correlations,[[null,null],[null,1]])
close(cash.rows[0].contribution,0)
close(cash.rows[1].contribution,100)
const sliced=check([100,...x],[-100,...y],75)
for(const k of ['dd','ret','vol'])close(sliced[k],hedge[k])
assert.throws(()=>check(x,[1,2]))
assert.throws(()=>check(x,[1,2,NaN,4]))
console.log('PASS weight, diversification, negative contributions, zero volatility, window alignment and invalid samples')
