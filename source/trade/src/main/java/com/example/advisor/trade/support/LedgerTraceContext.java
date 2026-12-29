package com.example.advisor.trade.support;

import com.example.advisor.trade.entity.DeliveryOrder;
import com.example.advisor.trade.entity.TradeOrder;
import org.springframework.util.StringUtils;

import java.util.Locale;

public record LedgerTraceContext(
        Long tradeOrderId,
        Long deliveryOrderId,
        String businessKey,
        String sourceType,
        Long sourceId,
        Long wealthAccountId,
        Long fundId,
        Long reversalOfFlowId,
        Long reversalOfFeeId,
        String idempotencyKey) {

    public static LedgerTraceContext forOrder(TradeOrder order, String operationKey) {
        return new LedgerTraceContext(
                order.getId(),
                null,
                businessKey(order),
                resolveSourceType(order),
                resolveSourceId(order),
                order.getWealthAccountId(),
                null,
                null,
                null,
                idempotency("ORDER", order.getId(), null, operationKey));
    }

    public static LedgerTraceContext forDelivery(TradeOrder order, DeliveryOrder delivery, String operationKey) {
        return new LedgerTraceContext(
                order.getId(),
                delivery == null ? null : delivery.getId(),
                businessKey(order),
                resolveSourceType(order),
                resolveSourceId(order),
                delivery == null ? order.getWealthAccountId() : delivery.getWealthAccountId(),
                delivery == null ? null : delivery.getFundId(),
                null,
                null,
                idempotency("DELIVERY", order.getId(), delivery == null ? null : delivery.getId(), operationKey));
    }

    public LedgerTraceContext forFee(String feeType) {
        return new LedgerTraceContext(tradeOrderId, deliveryOrderId, businessKey, sourceType, sourceId,
                wealthAccountId, fundId, reversalOfFlowId, reversalOfFeeId,
                idempotencyKey == null ? null : "FEE:" + idempotencyKey + ":" + normalize(feeType));
    }

    public LedgerTraceContext withReversalOfFlow(Long reversalFlowId) {
        return new LedgerTraceContext(tradeOrderId, deliveryOrderId, businessKey, sourceType, sourceId,
                wealthAccountId, fundId, reversalFlowId, reversalOfFeeId, idempotencyKey);
    }

    public LedgerTraceContext withReversalOfFee(Long reversalFeeId) {
        return new LedgerTraceContext(tradeOrderId, deliveryOrderId, businessKey, sourceType, sourceId,
                wealthAccountId, fundId, reversalOfFlowId, reversalFeeId, idempotencyKey);
    }

    private static String businessKey(TradeOrder order) {
        if (StringUtils.hasText(order.getBusinessKey())) {
            return order.getBusinessKey();
        }
        return order.getId() == null ? null : "ORDER:" + order.getId();
    }

    private static String resolveSourceType(TradeOrder order) {
        String orderType = normalize(order.getOrderType());
        if ("BUY".equals(orderType)) {
            return "CLIENT_BUY";
        }
        if ("REDEEM".equals(orderType) || "SELL".equals(orderType)) {
            return "CLIENT_REDEEM";
        }
        if ("REBALANCE".equals(orderType)) {
            return "REBALANCE_TRADE";
        }
        if ("ACCOUNT_REBALANCE".equals(orderType)) {
            return "ACCOUNT_REBALANCE";
        }
        if ("ERROR_RETRY".equals(orderType)) {
            return "ERROR_RETRY";
        }
        if (StringUtils.hasText(order.getSourceType())) {
            return normalize(order.getSourceType());
        }
        return StringUtils.hasText(orderType) ? orderType : "SETTLEMENT";
    }

    private static Long resolveSourceId(TradeOrder order) {
        String sourceType = resolveSourceType(order);
        if ("REBALANCE_TRADE".equals(sourceType) && order.getTaskId() != null) {
            return order.getTaskId();
        }
        if ("ACCOUNT_REBALANCE".equals(sourceType) && order.getAccountRebalanceId() != null) {
            return order.getAccountRebalanceId();
        }
        if ("ERROR_RETRY".equals(sourceType) && order.getErrorRecordId() != null) {
            return order.getErrorRecordId();
        }
        return order.getId();
    }

    private static String idempotency(String scope, Long orderId, Long deliveryId, String operationKey) {
        StringBuilder key = new StringBuilder(scope).append(":ORDER:").append(orderId == null ? "NA" : orderId);
        if (deliveryId != null) {
            key.append(":DELIVERY:").append(deliveryId);
        }
        key.append(":").append(normalize(operationKey));
        return key.toString();
    }

    private static String normalize(String value) {
        return StringUtils.hasText(value) ? value.trim().toUpperCase(Locale.ROOT) : "UNKNOWN";
    }
}
