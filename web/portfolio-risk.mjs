import {interval} from './analysis.mjs'

const sum=xs=>xs.reduce((s,x)=>s+x,0)
const dot=(xs,ys)=>xs.reduce((s,x,i)=>s+x*ys[i],0)
function center(xs){
  const mean=sum(xs)/xs.length
  const deviations=xs.map(x=>x-mean)
  return {deviations,norm:Math.sqrt(dot(deviations,deviations))}
}

// Inputs: aligned daily returns and constant portfolio weights, both in percent.
// Each signed contribution is the component's share of total historical volatility.
export function portfolioRisk(funds,period){
  if(!Number.isInteger(period)||period<2||!funds.length)throw Error('观察期或组合成分不足')
  const daily=Array(period).fill(0)
  const series=funds.map(f=>{
    const r=f.r?.slice(-period)
    if(r?.length!==period||!r.every(Number.isFinite)||!Number.isFinite(f.weight))throw Error('组合成分缺少有效的权重或共同收益数据')
    r.forEach((x,t)=>{daily[t]+=x*f.weight/100})
    return center(r)
  })
  const {vol,dd,ret}=interval([{daily}],0,period)
  const portfolio=center(daily)
  const eps=1e-12*Math.sqrt(period-1)
  const rows=funds.map((f,i)=>{
    const {norm,deviations}=series[i]
    const contribution=portfolio.norm<=eps?null:f.weight*dot(deviations,portfolio.deviations)/portfolio.norm**2
    return {...f,vol:norm*Math.sqrt(252/(period-1)),contribution}
  })
  let highest=null
  const correlations=series.map(()=>Array(funds.length).fill(null))
  series.forEach((a,i)=>{
    if(a.norm<=eps)return
    correlations[i][i]=1
    for(let j=i+1;j<series.length;j++){
      const b=series[j]
      if(b.norm<=eps)continue
      const value=Math.max(-1,Math.min(1,dot(a.deviations,b.deviations)/(a.norm*b.norm)))
      correlations[i][j]=correlations[j][i]=value
      if(!highest||value>highest.value)highest={i,j,value}
    }
  })
  return {vol,dd,ret,rows,correlations,highest}
}
