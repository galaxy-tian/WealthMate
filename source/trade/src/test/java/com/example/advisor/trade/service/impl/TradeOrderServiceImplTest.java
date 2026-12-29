package com.example.advisor.trade.service.impl;

import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.trade.dto.TradeOrderRejectRequest;
import com.example.advisor.trade.entity.RebalanceTask;
import com.example.advisor.trade.entity.TradeOrder;
import com.example.advisor.trade.entity.TradeOrderItem;
import com.example.advisor.trade.mapper.DeliveryOrderMapper;
import com.example.advisor.trade.mapper.AccountRebalanceMapper;
import com.example.advisor.trade.mapper.RebalanceTaskMapper;
import com.example.advisor.trade.mapper.TradeOrderItemMapper;
import com.example.advisor.trade.mapper.TradeOrderMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TradeOrderServiceImplTest {
    @org.mockito.Mock private ExecutionPricing executionPricing;

    @Mock
    private TradeOrderMapper tradeOrderMapper;
    @Mock
    private TradeOrderItemMapper tradeOrderItemMapper;
    @Mock
    private DeliveryOrderMapper deliveryOrderMapper;
    @Mock
    private AccountRebalanceMapper accountRebalanceMapper;
    @Mock
    private RebalanceTaskMapper rebalanceTaskMapper;
    @Mock
    private TradeParentStatusAggregator parentStatusAggregator;

    @Mock private com.example.advisor.trade.support.BusinessNoAllocator numbers;
    @Mock private RetryOrderLifecycle retries;

    @org.mockito.Mock private com.example.advisor.trade.service.impl.FundingPreflight fundingSupport;
    @InjectMocks
    private TradeOrderServiceImpl tradeOrderService;

    @Test
    void submitOrderSuccess() {
        TradeOrder order = new TradeOrder();
        order.setId(1L);
        order.setStatus("CREATED");
        order.setOrderType("REBALANCE");
        order.setTaskId(100L);

        TradeOrderItem item = new TradeOrderItem();
        item.setId(11L);
        item.setOrderId(1L);
        item.setStatus("CREATED");
        item.setDirection("BUY");
        item.setAmount(java.math.BigDecimal.TEN);

        RebalanceTask task = new RebalanceTask();
        task.setId(100L);
        task.setApprovedAt(java.time.LocalDateTime.now());
        task.setApprovedBy(9L);
        task.setStatus("ORDER_GENERATED");

        when(tradeOrderMapper.selectByIdForUpdate(1L)).thenReturn(order);
        when(tradeOrderItemMapper.selectList(any())).thenReturn(List.of(item));
        when(tradeOrderMapper.updateById(any(TradeOrder.class))).thenReturn(1);
        when(tradeOrderItemMapper.updateById(any(TradeOrderItem.class))).thenReturn(1);
        when(numbers.nextSettlementNo()).thenReturn("ST01");
        when(deliveryOrderMapper.selectCount(any())).thenReturn(0L);
        when(deliveryOrderMapper.batchInsert(any())).thenReturn(1);
        when(rebalanceTaskMapper.selectByIdForUpdate(100L)).thenReturn(task);

        tradeOrderService.submitOrder(1L);

        ArgumentCaptor<TradeOrder> orderCaptor = ArgumentCaptor.forClass(TradeOrder.class);
        verify(tradeOrderMapper).updateById(orderCaptor.capture());
        assertEquals("SUBMITTED", orderCaptor.getValue().getStatus());

        ArgumentCaptor<TradeOrderItem> itemCaptor = ArgumentCaptor.forClass(TradeOrderItem.class);
        verify(tradeOrderItemMapper).updateById(itemCaptor.capture());
        assertEquals("SUBMITTED", itemCaptor.getValue().getStatus());

        verify(parentStatusAggregator).refreshForOrder(order);
    }

    @Test
    void rejectCreatedOrderSuccess() {
        TradeOrder order = new TradeOrder();
        order.setId(2L);
        order.setStatus("CREATED");
        order.setOrderType("REBALANCE");

        TradeOrderItem item = new TradeOrderItem();
        item.setId(22L);
        item.setOrderId(2L);
        item.setStatus("CREATED");
        item.setDirection("BUY");
        item.setAmount(java.math.BigDecimal.TEN);

        TradeOrderRejectRequest request = new TradeOrderRejectRequest();
        request.setOrderId(2L);
        request.setRejectReason("人工驳回");

        when(tradeOrderMapper.selectByIdForUpdate(2L)).thenReturn(order);
        when(tradeOrderMapper.updateById(any(TradeOrder.class))).thenReturn(1);
        when(tradeOrderItemMapper.selectList(any())).thenReturn(List.of(item));
        when(tradeOrderItemMapper.updateById(any(TradeOrderItem.class))).thenReturn(1);

        tradeOrderService.rejectOrder(request);

        ArgumentCaptor<TradeOrder> orderCaptor = ArgumentCaptor.forClass(TradeOrder.class);
        verify(tradeOrderMapper).updateById(orderCaptor.capture());
        assertEquals("REJECTED", orderCaptor.getValue().getStatus());
        assertEquals("人工驳回", orderCaptor.getValue().getRejectReason());
    }

    @Test
    void rejectNonCreatedOrderThrowsBusinessException() {
        TradeOrder order = new TradeOrder();
        order.setId(3L);
        order.setStatus("SUBMITTED");

        TradeOrderRejectRequest request = new TradeOrderRejectRequest();
        request.setOrderId(3L);
        request.setRejectReason("人工驳回");

        when(tradeOrderMapper.selectByIdForUpdate(3L)).thenReturn(order);

        BusinessException exception = assertThrows(BusinessException.class, () -> tradeOrderService.rejectOrder(request));

        assertEquals(400, exception.getCode());
    }

    @Test
    void submitConfirmedOrderThrowsBusinessException() {
        TradeOrder order = new TradeOrder();
        order.setId(4L);
        order.setStatus("CONFIRMED");
        when(tradeOrderMapper.selectByIdForUpdate(4L)).thenReturn(order);

        BusinessException exception = assertThrows(BusinessException.class, () -> tradeOrderService.submitOrder(4L));

        assertEquals(400, exception.getCode());
    }

    @Test
    void cannotCancelSinglePlanOrderAfterAnotherOperatorSubmittedIt() {
        TradeOrder order = new TradeOrder();
        order.setId(6L);
        order.setOrderType("ACCOUNT_REBALANCE");
        order.setStatus("SUBMITTED");
        when(tradeOrderMapper.selectByIdForUpdate(6L)).thenReturn(order);

        BusinessException error = assertThrows(BusinessException.class, () -> tradeOrderService.cancelOrder(6L));

        assertEquals(400, error.getCode());
        assertEquals("SUBMITTED", order.getStatus());
        org.mockito.Mockito.verifyNoInteractions(tradeOrderItemMapper, deliveryOrderMapper, parentStatusAggregator);
    }

    @Test
    void cancelConfirmedOrderThrowsBusinessException() {
        TradeOrder order = new TradeOrder();
        order.setId(5L);
        order.setStatus("CONFIRMED");
        when(tradeOrderMapper.selectByIdForUpdate(5L)).thenReturn(order);

        BusinessException exception = assertThrows(BusinessException.class, () -> tradeOrderService.cancelOrder(5L));

        assertEquals(400, exception.getCode());
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings={"CANCELLED", "REJECTED", "PENDING_APPROVAL", "PARTIAL_CONFIRMED", "FAILED"})
    void onlyCreatedCanBeReviewed(String status) {
        TradeOrder order = new TradeOrder();
        order.setStatus(status);
        order.setOrderType("REBALANCE");
        when(tradeOrderMapper.selectByIdForUpdate(3L)).thenReturn(order);
        assertThrows(BusinessException.class, () -> tradeOrderService.submitOrder(3L));
        assertThrows(BusinessException.class, () -> tradeOrderService.rejectOrder(3L, null));
        org.mockito.Mockito.verifyNoInteractions(tradeOrderItemMapper, deliveryOrderMapper, parentStatusAggregator);
    }

    @Test
    void replayDoesNotReissueOrTouchAnyPriorDeliveries() {
        TradeOrder order = new TradeOrder();
        order.setStatus("SUBMITTED");
        when(tradeOrderMapper.selectByIdForUpdate(3L)).thenReturn(order);
        tradeOrderService.submitOrder(3L);
        org.mockito.Mockito.verifyNoInteractions(tradeOrderItemMapper, deliveryOrderMapper, parentStatusAggregator, numbers);
    }

    @Test
    void emptyLinesAndInvalidReasonsDoNotChangeOrder() {
        TradeOrder order = new TradeOrder();
        order.setStatus("CREATED");
        order.setOrderType("REBALANCE");
        when(tradeOrderMapper.selectByIdForUpdate(3L)).thenReturn(order);
        assertThrows(BusinessException.class, () -> tradeOrderService.submitOrder(3L));
        for (String reason : List.of(" ", "　", "长".repeat(501))) {
            TradeOrderRejectRequest input = new TradeOrderRejectRequest();
            input.setRejectReason(reason);
            assertThrows(BusinessException.class, () -> tradeOrderService.rejectOrder(3L,input));
        }
        assertEquals("CREATED",order.getStatus());
        org.mockito.Mockito.verifyNoInteractions(deliveryOrderMapper, parentStatusAggregator);
    }
}
