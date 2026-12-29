package com.example.advisor.trade.service.impl;

import com.example.advisor.trade.entity.AccountRebalance;
import com.example.advisor.trade.entity.ErrorTradeRecord;
import com.example.advisor.trade.entity.RebalanceTask;
import com.example.advisor.trade.entity.TradeOrder;
import com.example.advisor.trade.mapper.AccountRebalanceMapper;
import com.example.advisor.trade.mapper.ErrorTradeRecordMapper;
import com.example.advisor.trade.mapper.RebalanceTaskMapper;
import com.example.advisor.trade.mapper.TradeOrderMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TradeParentStatusAggregatorTest {

    @Mock
    private RebalanceTaskMapper rebalanceTaskMapper;
    @Mock
    private AccountRebalanceMapper accountRebalanceMapper;
    @Mock
    private TradeOrderMapper tradeOrderMapper;
    @Mock
    private ErrorTradeRecordMapper errorTradeRecordMapper;

    @org.mockito.Mock private com.example.advisor.trade.service.impl.FundingPreflight fundingSupport;
    @InjectMocks
    private TradeParentStatusAggregator aggregator;

    @Test
    void failedChildKeepsParentExecuting() {
        RebalanceTask task = new RebalanceTask();
        task.setId(10L);
        task.setStatus("COMPLETED");
        task.setTaskStatus("COMPLETED");

        TradeOrder confirmed = order(1L, "CONFIRMED");
        TradeOrder failed = order(2L, "FAILED");

        when(rebalanceTaskMapper.selectByIdForUpdate(10L)).thenReturn(task);
        when(tradeOrderMapper.selectList(any())).thenReturn(List.of(confirmed, failed));
        when(errorTradeRecordMapper.selectList(any())).thenReturn(List.of());

        aggregator.refreshRebalanceTask(10L);

        ArgumentCaptor<RebalanceTask> captor = ArgumentCaptor.forClass(RebalanceTask.class);
        verify(rebalanceTaskMapper).updateById(captor.capture());
        assertEquals("EXECUTING", captor.getValue().getStatus());
    }

    @Test
    void allChildrenConfirmedCompletesParent() {
        RebalanceTask task = new RebalanceTask();
        task.setId(11L);
        task.setStatus("EXECUTING");
        task.setTaskStatus("EXECUTING");

        when(rebalanceTaskMapper.selectByIdForUpdate(11L)).thenReturn(task);
        when(tradeOrderMapper.selectList(any())).thenReturn(List.of(order(1L, "CONFIRMED"), order(2L, "CONFIRMED")));

        aggregator.refreshRebalanceTask(11L);

        ArgumentCaptor<RebalanceTask> captor = ArgumentCaptor.forClass(RebalanceTask.class);
        verify(rebalanceTaskMapper).updateById(captor.capture());
        assertEquals("COMPLETED", captor.getValue().getStatus());
    }

    @Test
    void allCancelledChildrenCancelRebalanceTask() {
        RebalanceTask task = new RebalanceTask();
        task.setId(12L);
        task.setStatus("EXECUTING");
        task.setTaskStatus("EXECUTING");

        when(rebalanceTaskMapper.selectByIdForUpdate(12L)).thenReturn(task);
        when(tradeOrderMapper.selectList(any())).thenReturn(List.of(order(1L, "CANCELLED"), order(2L, "CANCELLED")));

        aggregator.refreshRebalanceTask(12L);

        ArgumentCaptor<RebalanceTask> captor = ArgumentCaptor.forClass(RebalanceTask.class);
        verify(rebalanceTaskMapper).updateById(captor.capture());
        assertEquals("CANCELLED", captor.getValue().getStatus());
        assertEquals("CANCELLED", captor.getValue().getTaskStatus());
    }

    @Test
    void inactiveNonCancelledChildrenRejectRebalanceTask() {
        RebalanceTask task = new RebalanceTask();
        task.setId(13L);
        task.setStatus("EXECUTING");
        task.setTaskStatus("EXECUTING");

        when(rebalanceTaskMapper.selectByIdForUpdate(13L)).thenReturn(task);
        when(tradeOrderMapper.selectList(any())).thenReturn(List.of(order(1L, "REJECTED"), order(2L, "CANCELLED")));

        aggregator.refreshRebalanceTask(13L);

        ArgumentCaptor<RebalanceTask> captor = ArgumentCaptor.forClass(RebalanceTask.class);
        verify(rebalanceTaskMapper).updateById(captor.capture());
        assertEquals("REJECTED", captor.getValue().getStatus());
    }

    @Test
    void partialFailureMakesAccountRebalancePartiallyCompleted() {
        AccountRebalance rebalance = new AccountRebalance();
        rebalance.setId(31L);
        rebalance.setStatus("EXECUTING");

        when(accountRebalanceMapper.selectByIdForUpdate(31L)).thenReturn(rebalance);
        when(tradeOrderMapper.selectList(any())).thenReturn(List.of(order(1L, "CONFIRMED"), order(2L, "FAILED")));
        when(errorTradeRecordMapper.selectList(any())).thenReturn(List.of());

        aggregator.refreshAccountRebalance(31L);

        ArgumentCaptor<AccountRebalance> captor = ArgumentCaptor.forClass(AccountRebalance.class);
        verify(accountRebalanceMapper).updateById(captor.capture());
        assertEquals("PARTIAL_COMPLETED", captor.getValue().getStatus());
    }

    @Test
    void resolvedErrorWithSuccessfulRetryCompletesAccountRebalance() {
        AccountRebalance rebalance = new AccountRebalance();
        rebalance.setId(32L);
        rebalance.setStatus("EXECUTING");
        TradeOrder failed = order(2L, "FAILED");
        ErrorTradeRecord record = new ErrorTradeRecord();
        record.setHandleStatus("RESOLVED");
        record.setRetryOrderId(99L);

        when(accountRebalanceMapper.selectByIdForUpdate(32L)).thenReturn(rebalance);
        when(tradeOrderMapper.selectList(any())).thenReturn(List.of(order(1L, "CONFIRMED"), failed));
        when(errorTradeRecordMapper.selectList(any())).thenReturn(List.of(record), List.of(), List.of(record));
        TradeOrder retry = order(99L, "SUCCESS");
        retry.setOriginalOrderId(2L);
        when(tradeOrderMapper.selectById(99L)).thenReturn(retry);
        when(tradeOrderMapper.selectCount(any())).thenReturn(0L);

        aggregator.refreshAccountRebalance(32L);

        ArgumentCaptor<AccountRebalance> captor = ArgumentCaptor.forClass(AccountRebalance.class);
        verify(accountRebalanceMapper).updateById(captor.capture());
        assertEquals("COMPLETED", captor.getValue().getStatus());
    }

    private TradeOrder order(Long id, String status) {
        TradeOrder order = new TradeOrder();
        order.setId(id);
        order.setTaskId(10L);
        order.setOrderType("REBALANCE");
        order.setStatus(status);
        return order;
    }
}
