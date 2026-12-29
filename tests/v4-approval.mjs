import {api,assert} from './v4-api.mjs'
const trader=(...args)=>api('trader',...args)
const admin=(...args)=>api('admin',...args)
const base='/api/portfolio-products', approvals='/api/product-approvals'
const pending=async()=>Number((await admin('/api/dashboard/summary')).pendingApprovalProductCount)
const start=await pending()
const stamp=Date.now()
const body={productName:'普通产品审批'+stamp,productCode:'VA'+stamp,formMetadata:{supportBuy:false,supportRedeem:true},riskLevel:'HIGH',productType:'STRATEGY_PRODUCT',investPeriod:'LONG',description:'验收申请和业务版本',initialRule:{minBuyAmount:10,minAppendAmount:10,minRedeemAmount:10,lockPeriodDays:0,buyFeeRate:0.001,redeemFeeRate:0.0015,advisoryFeeRate:0.003,buyConfirmDays:1,redeemConfirmDays:3}}
const {productId}=await trader(base,body)
const id=base+'/'+productId,submit=()=>trader(approvals+'/submit',{productId,opinion:'提交审核'})
await trader(approvals+'/submit',{productId,opinion:'无成分应阻止'},'POST',400)
const holdings={productId,holdings:[1,2,3,4,5].map((fundId,sortNo)=>({fundId,targetWeight:0.2,sortNo}))}
await trader(id+'/funds',holdings,'PUT')
await trader(id+'/asset-allocation',['STOCK','BOND'].map((assetType,sortNo)=>({assetType,targetRatio:0.5,lowerLimit:0,upperLimit:1,sortNo})),'PUT')
const initial=await submit()
assert.equal(await pending(),start+1)
await trader(id+'/funds',holdings,'PUT',400)
const decision={approvalId:initial.approvalId,decision:'REJECTED',opinion:'退回补充信息'}
await trader(approvals+'/decision',decision,'POST',403)
await admin(approvals+'/decision',decision)
assert.equal(await pending(),start)
const second=await submit()
assert.notEqual(second.approvalId,initial.approvalId)
assert.equal(await pending(),start+1)
await admin(approvals+'/decision',{approvalId:second.approvalId,decision:'APPROVED',opinion:'复核通过'})
assert.equal(await pending(),start)
assert.equal((await trader(id)).status,'APPROVED')
console.log('V4 approval OK',JSON.stringify({productId,pending:start,reject:initial.approvalId,approve:second.approvalId}))
