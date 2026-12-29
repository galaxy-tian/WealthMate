package com.example.advisor.trade.service.impl;

import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.trade.dto.SettlementConfirmItemRequest;
import com.example.advisor.trade.dto.SettlementConfirmRequest;
import com.example.advisor.trade.entity.DeliveryOrder;
import com.example.advisor.trade.entity.TradeOrder;
import com.example.advisor.trade.entity.TradeOrderItem;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** Reconcile a complete report with the locked order before any ledger writes, including on replay. */
final class SettlementReport {
    private SettlementReport() {}

    static Map<Long, SettlementConfirmItemRequest> validate(TradeOrder order, List<TradeOrderItem> items,
            List<DeliveryOrder> deliveries, SettlementConfirmRequest request, String result, boolean replay) {
        return validate(order, items, deliveries, request, result, replay, Map.of());
    }

    static Map<Long, SettlementConfirmItemRequest> validate(TradeOrder order, List<TradeOrderItem> items,
            List<DeliveryOrder> deliveries, SettlementConfirmRequest request, String result, boolean replay,
            Map<Long, ExecutionPricing.Price> pricing) {
        Map<Long, DeliveryOrder> byItem = new HashMap<>();
        Map<Long, Long> byDelivery = new HashMap<>();
        for (DeliveryOrder d : deliveries) {
            if (!order.getId().equals(d.getOrderId()) || !order.getWealthAccountId().equals(d.getWealthAccountId())
                    || byItem.put(d.getOrderItemId(), d) != null
                    || (d.getId() != null && byDelivery.put(d.getId(), d.getOrderItemId()) != null)) {
                throw new BusinessException(409, "交割记录重复或与交易单、账户不匹配");
            }
        }
        if (items.size() != deliveries.size()) throw new BusinessException(409, "交割记录未覆盖全部交易明细");
        // Only omission of items opts into the historical whole-order shortcut. [] is never a shortcut.
        List<SettlementConfirmItemRequest> rows = request.getItems();
        int code = replay ? 409 : 400;
        Map<Long, SettlementConfirmItemRequest> reports = new HashMap<>();
        if (rows == null) {
            if ("PARTIAL_SUCCESS".equals(result)) throw new BusinessException(code, "部分成交必须逐笔登记");
            for (TradeOrderItem item : items) {
                SettlementConfirmItemRequest row = new SettlementConfirmItemRequest();
                row.setResult(result);
                reports.put(item.getId(), row);
            }
        } else {
            if (rows.size() != items.size()) throw new BusinessException(code, "回报必须覆盖全部交易明细");
            for (SettlementConfirmItemRequest row : rows) {
                if (row == null) throw new BusinessException(code, "回报明细不能为空");
                Long id = row.getOrderItemId() == null ? byDelivery.get(row.getDeliveryId()) : row.getOrderItemId();
                if (id == null || !byItem.containsKey(id) || reports.put(id, row) != null
                        || (row.getDeliveryId() != null && !id.equals(byDelivery.get(row.getDeliveryId())))) {
                    throw new BusinessException(code, "交割明细重复、不属于本单或与基金交易明细不匹配");
                }
            }
        }
        boolean hasFill = false;
        boolean hasFailure = false;
        for (TradeOrderItem item : items) {
            DeliveryOrder d = byItem.get(item.getId());
            if (d == null || !item.getFundId().equals(d.getFundId()) || !Objects.equals(item.getDirection(), d.getDirection())
                    || !Set.of("BUY", "SELL", "REDEEM", "SUBSCRIBE").contains(String.valueOf(item.getDirection()))
                    || !order.getId().equals(item.getOrderId()) || (!replay && !"SUBMITTED".equals(item.getStatus()))) {
                throw new BusinessException(409, "请核对交割单对应的基金、方向与明细状态");
            }
            boolean buy = Set.of("BUY", "SUBSCRIBE").contains(item.getDirection());
            if (("BUY".equals(order.getOrderType()) && !buy) || ("REDEEM".equals(order.getOrderType()) && buy))
                throw new BusinessException(409, "委托方向与基金交易明细不一致");
            SettlementConfirmItemRequest row = reports.get(item.getId());
            String outcome = Objects.toString(row.getResult(), "").trim().toUpperCase(Locale.ROOT);
            if (!Set.of("SUCCESS", "PARTIAL_SUCCESS", "FAILED").contains(outcome)) {
                throw new BusinessException(code, "逐笔交割结果只能为成功、部分成功或失败");
            }
            row.setResult(outcome);
            hasFill |= !"FAILED".equals(outcome);
            hasFailure |= !"SUCCESS".equals(outcome);
            var price = pricing.get(item.getId());
            if (price == null && (row.getTradeDate() != null || row.getExecutionNav() != null))
                throw new BusinessException(code, "历史委托没有计价日期，不能指定成交净值");
            if (price != null && !"FAILED".equals(outcome)) price.calculate(row, item, buy, code);
            normalize(row, item, request, code, price != null);
            if (replay && (!outcome.equals(d.getResult()) || !same(row.getConfirmedAmount(), d.getConfirmedAmount())
                    || (row.getConfirmedShare() != null && !same(row.getConfirmedShare(), d.getConfirmedShare()))
                    || !Objects.equals(row.getErrorReason(), d.getErrorReason()) || !Objects.equals(row.getErrorCode(), d.getErrorCode()))) {
                throw new BusinessException(409, "回报与原交割结果不一致，原记录未修改");
            }
        }
        String summary = !hasFill ? "FAILED" : hasFailure ? "PARTIAL_SUCCESS" : "SUCCESS";
        if (!summary.equals(result)) throw new BusinessException(code, "整单结果与逐笔结果不一致");
        return reports;
    }

    private static void normalize(SettlementConfirmItemRequest row, TradeOrderItem item,
                                  SettlementConfirmRequest request, int code, boolean priced) {
        BigDecimal amount = row.getConfirmedAmount();
        BigDecimal share = row.getConfirmedShare();
        BigDecimal limit = item.getAmount();
        BigDecimal units = item.getShareAmount();
        boolean full = "SUCCESS".equals(row.getResult());
        if (limit == null || limit.signum() <= 0) throw new BusinessException(409, "原申请金额无效");
        if (!full) {
            String reason = StringUtils.hasText(row.getErrorReason()) ? row.getErrorReason() : request.getErrorReason();
            String error = StringUtils.hasText(row.getErrorCode()) ? row.getErrorCode() : request.getErrorCode();
            if (!StringUtils.hasText(reason) || reason.trim().length() > 500 || (error != null && error.length() > 64)) {
                throw new BusinessException(code, "请填写未成交原因（1–500 字），错误码最多 64 字");
            }
            row.setErrorReason(reason.trim());
            row.setErrorCode(StringUtils.hasText(error) ? error.trim() : "FAILED".equals(row.getResult())
                    ? "SETTLEMENT_FAILED" : "PARTIAL_SETTLEMENT_FAILED");
        } else {
            row.setErrorCode(null);
            row.setErrorReason(null);
        }
        if ("FAILED".equals(row.getResult())) {
            if (!same(amount, null) || !same(share, null)) throw new BusinessException(code, "失败明细不能有成交金额或份额");
            row.setConfirmedAmount(BigDecimal.ZERO);
            row.setConfirmedShare(BigDecimal.ZERO);
            return;
        }
        if (priced) {
            if (!valid(amount) || !valid(share)) throw new BusinessException(code,"成交金额或份额过小");
            return;
        }
        if (full && amount == null) amount = limit;
        if (!valid(amount) || (full ? amount.compareTo(limit) != 0 : amount.compareTo(limit) >= 0)) {
            throw new BusinessException(code, full ? "全额成功的确认金额必须等于申请金额" : "部分成功确认金额必须大于零且小于申请金额");
        }
        if (units != null && units.signum() > 0) {
            if (share == null) share = full ? units : units.multiply(amount).divide(limit, 6, RoundingMode.HALF_UP);
            if (full ? share.compareTo(units) != 0 : share.compareTo(units) >= 0) {
                throw new BusinessException(code, full ? "全额成功的确认份额须等于申请份额" : "部分成功确认份额必须小于申请份额");
            }
        }
        if (share != null && !valid(share)) throw new BusinessException(code, "确认份额须大于零且最多六位小数");
        row.setConfirmedAmount(amount);
        row.setConfirmedShare(share);
    }

    private static boolean same(BigDecimal a, BigDecimal b) {
        return Objects.requireNonNullElse(a, BigDecimal.ZERO).compareTo(Objects.requireNonNullElse(b, BigDecimal.ZERO)) == 0;
    }

    private static boolean valid(BigDecimal value) {
        return value != null && value.signum() > 0 && value.stripTrailingZeros().scale() <= 6
                && value.precision() - value.scale() <= 14;
    }
}
