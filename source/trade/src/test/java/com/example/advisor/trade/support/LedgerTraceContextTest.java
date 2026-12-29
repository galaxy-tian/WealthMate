package com.example.advisor.trade.support;

import com.example.advisor.trade.entity.DeliveryOrder;
import com.example.advisor.trade.entity.TradeOrder;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class LedgerTraceContextTest {

    @Test
    void forOrderBuildsClientBuyTraceContextAndFallbackBusinessKey() {
        TradeOrder order = order(10L, " buy ");
        order.setWealthAccountId(88L);

        LedgerTraceContext context = LedgerTraceContext.forOrder(order, "submit");

        assertEquals(10L, context.tradeOrderId());
        assertNull(context.deliveryOrderId());
        assertEquals("ORDER:10", context.businessKey());
        assertEquals("CLIENT_BUY", context.sourceType());
        assertEquals(10L, context.sourceId());
        assertEquals(88L, context.wealthAccountId());
        assertEquals("ORDER:ORDER:10:SUBMIT", context.idempotencyKey());
    }

    @Test
    void forDeliveryUsesDeliveryAccountFundAndAccountRebalanceSource() {
        TradeOrder order = order(20L, "ACCOUNT_REBALANCE");
        order.setBusinessKey("BIZ-20");
        order.setAccountRebalanceId(55L);
        order.setWealthAccountId(88L);
        DeliveryOrder delivery = new DeliveryOrder();
        delivery.setId(99L);
        delivery.setWealthAccountId(188L);
        delivery.setFundId(7L);

        LedgerTraceContext context = LedgerTraceContext.forDelivery(order, delivery, "confirm settlement");

        assertEquals(20L, context.tradeOrderId());
        assertEquals(99L, context.deliveryOrderId());
        assertEquals("BIZ-20", context.businessKey());
        assertEquals("ACCOUNT_REBALANCE", context.sourceType());
        assertEquals(55L, context.sourceId());
        assertEquals(188L, context.wealthAccountId());
        assertEquals(7L, context.fundId());
        assertEquals("DELIVERY:ORDER:20:DELIVERY:99:CONFIRM SETTLEMENT", context.idempotencyKey());
    }

    @Test
    void deliveryContextFallsBackToOrderWhenDeliveryIsMissing() {
        TradeOrder order = order(30L, "ERROR_RETRY");
        order.setErrorRecordId(777L);
        order.setWealthAccountId(188L);

        LedgerTraceContext context = LedgerTraceContext.forDelivery(order, null, null);

        assertNull(context.deliveryOrderId());
        assertEquals("ERROR_RETRY", context.sourceType());
        assertEquals(777L, context.sourceId());
        assertEquals(188L, context.wealthAccountId());
        assertNull(context.fundId());
        assertEquals("DELIVERY:ORDER:30:UNKNOWN", context.idempotencyKey());
    }

    @Test
    void feeAndReversalContextsPreserveLedgerTraceLineage() {
        LedgerTraceContext base = LedgerTraceContext.forOrder(order(40L, "REBALANCE"), "post");

        LedgerTraceContext fee = base.forFee(" advisory fee ");
        LedgerTraceContext reversedFlow = fee.withReversalOfFlow(501L);
        LedgerTraceContext reversedFee = reversedFlow.withReversalOfFee(601L);

        assertEquals("REBALANCE_TRADE", base.sourceType());
        assertEquals("FEE:ORDER:ORDER:40:POST:ADVISORY FEE", fee.idempotencyKey());
        assertEquals(501L, reversedFlow.reversalOfFlowId());
        assertNull(reversedFlow.reversalOfFeeId());
        assertEquals(501L, reversedFee.reversalOfFlowId());
        assertEquals(601L, reversedFee.reversalOfFeeId());
    }

    private TradeOrder order(Long id, String orderType) {
        TradeOrder order = new TradeOrder();
        order.setId(id);
        order.setOrderType(orderType);
        order.setTaskId(6L);
        return order;
    }
}
