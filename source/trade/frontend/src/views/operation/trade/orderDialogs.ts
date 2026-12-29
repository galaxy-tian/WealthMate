import { ElMessage, ElMessageBox } from 'element-plus'
import type { TradeOrderDetail } from '@/types/trade'
import { reviewable, summary, typeName } from './orderReview'

export async function confirmInstruction(order: TradeOrderDetail) {
  if (!reviewable(order) || !order.items?.length) {
    ElMessage.warning('当前订单不能下单，请刷新核对状态及明细')
    return false
  }
  return ElMessageBox.confirm(summary(order) + ' 请确认逐笔指令，提交后将进入交割队列。', `下单 ${order.orderNo}`, {
    confirmButtonText: '确认下单', cancelButtonText: '取消', closeOnClickModal: false, autofocus: false,
  }).then(() => true, () => false)
}
export async function rejectionReason(order: TradeOrderDetail) {
  const retry = order.orderType === 'ERROR_RETRY'
  const effect = retry ? '此补单将失效，不能再下单或交割。仍需补足时，须回到原差错重新制单。' : '仅驳回此交易单，不撤销已通过的计划审批。'
  const result = await ElMessageBox.prompt(`${typeName(order.orderType)} · ${summary(order)} ${effect}`, `驳回 ${order.orderNo}`, {
    confirmButtonText: retry ? '确认驳回补单' : '确定', cancelButtonText: '取消', type: 'warning',
    inputPlaceholder: '请填写本次驳回原因，最多 500 字', closeOnClickModal: false, autofocus: false,
    inputValidator: value => !value?.trim() ? '原因不能为空' : value.length > 500 ? '原因最多 500 字' : true,
  }).catch(() => null)
  return result?.value.trim()
}
