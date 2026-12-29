import assert from 'node:assert/strict'
const tokens={}
export async function api(role,path,body,method=body?'POST':'GET',expected=0){
 if(!tokens[role]&&path!='/api/auth/login') tokens[role]=(await api(role,'/api/auth/login',{username:role,password:'FundDemo@2026'})).token
 const r=await fetch('http://127.0.0.1:5186'+path,{method,headers:{Authorization:tokens[role]?'Bearer '+tokens[role]:'','Content-Type':'application/json'},body:body?JSON.stringify(body):undefined})
 const j=await r.json()
 if(expected){assert.equal(j.success,false,role+path);assert.equal(j.code,expected,JSON.stringify(j).slice(0,200));return j}
 if(!r.ok||!j.success)throw Error(role+' '+path+' '+JSON.stringify(j).slice(0,290))
 return j.data
}
export {assert}