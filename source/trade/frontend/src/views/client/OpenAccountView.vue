<script setup lang="ts">
import {ref,onMounted} from 'vue'
import {useRouter,useRoute} from 'vue-router'
import {getBoundProfile,currentAccounts} from '@/api/currentClient'
import {getClientRequiredAgreements} from '@/api/agreement'
import {openWealthAccount} from '@/api/account'
import {getClientProductDetail} from '@/api/portfolio'
const router=useRouter(),route=useRoute()
const productId=Number(route.query.productId),person=ref(''),name=ref(''),busy=ref(false),agreed=ref(false),agreement=ref(0)
let customerId=0
const openingCash=ref<number>()
const buy=()=>router.replace({path:'/client/buy-confirm',query:{productId}})
onMounted(async()=>{
 if (!Number.isSafeInteger(productId)||productId<1) { await router.replace('/portfolios'); return }
 const me=await getBoundProfile()
 openingCash.value=me.openingCash
 customerId=me.customerId;person.value=me.customerName
 name.value=(await getClientProductDetail(productId)).data.productName || ""
 const accounts=(await currentAccounts()).data.records
 if(accounts.some(a=>a.productId===productId&&a.status==='ACTIVE')){await buy();return}
 const a=(await getClientRequiredAgreements(productId)).data
 if(a.length&&a.every(x=>x.signed))agreement.value=a[0].agreementId||0
})
async function open(){
 if(!agreed.value||!agreement.value||openingCash.value==null||busy.value)return
 busy.value=true
 try{
 await openWealthAccount({customerId,productId,agreementId:agreement.value,initialAmount:openingCash.value!})
 await buy()
 }finally{busy.value=false}
}
</script>
<template><section style="max-width:760px;margin:24px auto">
<h1>开通组合账户</h1>
<el-descriptions :column="1" border>
<el-descriptions-item label="客户">{{person}}</el-descriptions-item>
<el-descriptions-item label="投顾组合">{{name}}</el-descriptions-item>
<el-descriptions-item label="模拟初始资金">{{openingCash==null?'未配置':Number(openingCash).toFixed(2)+' 元'}}</el-descriptions-item>
<el-descriptions-item label="协议状态">{{agreement?'已签署':'待签署'}}</el-descriptions-item>
</el-descriptions>
<p style="margin:24px 0">实训账户仅用于模拟交易。开户后将记录初始入金，买入前仍需确认金额和费用。</p>
<el-button v-if="!agreement" type="primary" @click="router.push({path:'/client/agreement-sign',query:{productId}})">查看并签署协议</el-button>
<template v-else><el-checkbox v-model="agreed">确认开通本组合的模拟账户</el-checkbox>
<el-button type="primary" :disabled="!agreed" :loading="busy" @click="open">开户并继续买入</el-button></template></section></template>