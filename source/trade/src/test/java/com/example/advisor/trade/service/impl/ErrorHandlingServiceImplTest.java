package com.example.advisor.trade.service.impl;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.fund.entity.Fund;
import com.example.advisor.fund.mapper.FundCompanyMapper;
import com.example.advisor.fund.mapper.FundMapper;
import com.example.advisor.fund.mapper.FundReturnMapper;
import com.example.advisor.fund.mapper.FundRiskMetricMapper;
import com.example.advisor.portfolio.mapper.PortfolioProductMapper;
import com.example.advisor.trade.dto.ErrorReplaceFundRequest;
import com.example.advisor.trade.dto.ErrorTradeActionRequest;
import com.example.advisor.trade.entity.ErrorTradeReplacementCandidate;
import com.example.advisor.trade.dto.ErrorTradeQueryRequest;
import com.example.advisor.trade.dto.ErrorTradeResponse;
import com.example.advisor.trade.entity.DeliveryOrder;
import com.example.advisor.trade.entity.ErrorHandlingTask;
import com.example.advisor.trade.entity.ErrorTradeRecord;
import com.example.advisor.trade.entity.TradeOrder;
import com.example.advisor.trade.entity.TradeOrderItem;
import com.example.advisor.trade.entity.WealthAccount;
import com.example.advisor.trade.mapper.DeliveryOrderMapper;
import com.example.advisor.trade.mapper.ErrorHandlingTaskMapper;
import com.example.advisor.trade.mapper.ErrorTradeHandleLogMapper;
import com.example.advisor.trade.mapper.ErrorTradeReplacementCandidateMapper;
import com.example.advisor.trade.mapper.ErrorTradeRecordMapper;
import com.example.advisor.trade.mapper.TradeOrderItemMapper;
import com.example.advisor.trade.mapper.TradeOrderMapper;
import com.example.advisor.trade.mapper.WealthAccountMapper;
import com.example.advisor.trade.service.TradeOrderService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.never;

@ExtendWith(MockitoExtension.class)
class ErrorHandlingServiceImplTest {

    @Mock
    private ErrorHandlingTaskMapper errorHandlingTaskMapper;
    @Mock
    private ErrorTradeRecordMapper errorTradeRecordMapper;
    @Mock
    private ErrorTradeHandleLogMapper errorTradeHandleLogMapper;
    @Mock
    private ErrorTradeReplacementCandidateMapper candidateMapper;
    @Mock
    private DeliveryOrderMapper deliveryOrderMapper;
    @Mock
    private TradeOrderMapper tradeOrderMapper;
    @Mock
    private TradeOrderItemMapper tradeOrderItemMapper;
    @Mock
    private WealthAccountMapper wealthAccountMapper;
    @Mock
    private PortfolioProductMapper portfolioProductMapper;
    @Mock
    private FundMapper fundMapper;
    @Mock
    private FundCompanyMapper fundCompanyMapper;
    @Mock
    private FundRiskMetricMapper fundRiskMetricMapper;
    @Mock
    private FundReturnMapper fundReturnMapper;
    @Mock
    private TradeOrderService tradeOrderService;
    @Mock
    private TradeParentStatusAggregator parentStatusAggregator;

    @InjectMocks
    private ErrorHandlingServiceImpl errorHandlingService;

    @Test
    void searchErrorTradesPrioritizesShowcaseRecordInDefaultOrder() {
        ErrorTradeRecord record = new ErrorTradeRecord();
        record.setId(3853L);
        record.setErrorNo("SHOWERR03853");
        record.setHandleStatus("OPEN");

        Page<ErrorTradeRecord> page = new Page<>(1, 10);
        page.setRecords(List.of(record));
        page.setTotal(1);
        when(errorTradeRecordMapper.selectPage(any(Page.class), any())).thenReturn(page);

        PageResult<ErrorTradeResponse> result = errorHandlingService.searchErrorTrades(new ErrorTradeQueryRequest());

        assertEquals(1, result.getTotal());
        assertEquals(3853L, result.getRecords().get(0).getErrorId());
        ArgumentCaptor<Wrapper<ErrorTradeRecord>> wrapperCaptor = ArgumentCaptor.forClass(Wrapper.class);
        verify(errorTradeRecordMapper).selectPage(any(Page.class), wrapperCaptor.capture());
        String sqlSegment = wrapperCaptor.getValue().getSqlSegment();
        assertTrue(sqlSegment.contains("CASE WHEN id = 3853 THEN 0 ELSE 1 END"));
        assertTrue(sqlSegment.contains("create_time"));
    }

    @Test
    void legacyReplacementWithoutOriginalRecordIsRejected() {
        ErrorHandlingTask errorTask = new ErrorHandlingTask();
        errorTask.setId(1L);
        errorTask.setStatus("PENDING");

        ErrorReplaceFundRequest request = new ErrorReplaceFundRequest();
        request.setErrorTaskId(1L);
        request.setReplacementFundId(9L);

        when(errorHandlingTaskMapper.selectById(1L)).thenReturn(errorTask);
        assertThrows(BusinessException.class, () -> errorHandlingService.replaceFund(request));
        verify(errorHandlingTaskMapper, never()).updateById(any(ErrorHandlingTask.class));
    }

    @Test
    void resubmitSuccessGeneratesErrorRetryOrder() {
        ErrorHandlingTask errorTask = new ErrorHandlingTask();
        errorTask.setId(1L);
        errorTask.setStatus("REPLACED");
        errorTask.setReplacementFundId(9L);
        errorTask.setOriginalOrderId(100L);
        errorTask.setOriginalOrderItemId(101L);
        errorTask.setDeliveryOrderId(700L);

        Fund replacementFund = new Fund();
        replacementFund.setId(9L);
        replacementFund.setStatus(1);
        replacementFund.setRiskLevel(3);
        replacementFund.setFundType("BOND");

        Fund originalFund = new Fund();
        originalFund.setId(8L);
        originalFund.setStatus(1);
        originalFund.setRiskLevel(3);
        originalFund.setFundType("BOND");

        WealthAccount account = new WealthAccount();
        account.setId(200L);
        account.setStatus("ACTIVE");
        account.setTotalAsset(new BigDecimal("100000.00"));

        TradeOrder originalOrder = new TradeOrder();
        originalOrder.setId(100L);
        originalOrder.setTaskId(10L);
        originalOrder.setProductId(1L);
        originalOrder.setWealthAccountId(200L);

        TradeOrderItem originalItem = new TradeOrderItem();
        originalItem.setId(101L);
        originalItem.setDirection("BUY");
        originalItem.setAmount(new BigDecimal("8888.88"));
        originalItem.setShareAmount(new BigDecimal("123.45"));

        ErrorTradeRecord record = new ErrorTradeRecord();
        record.setId(300L);
        record.setSettlementId(700L);
        record.setOrderId(100L);
        record.setOrderDetailId(101L);
        record.setAccountId(200L);
        record.setOriginalFundId(8L);
        record.setReplacementFundId(9L);
        record.setFailedAmount(new BigDecimal("8888.88"));
        record.setFailedShare(new BigDecimal("123.45"));
        record.setHandleStatus("REPLACEMENT_SELECTED");

        when(errorHandlingTaskMapper.selectById(1L)).thenReturn(errorTask);
        when(errorTradeRecordMapper.selectOne(any())).thenReturn(record);
        when(errorTradeRecordMapper.selectByIdForUpdate(300L)).thenReturn(record);
        when(fundMapper.selectById(9L)).thenReturn(replacementFund);
        when(fundMapper.selectById(8L)).thenReturn(originalFund);
        when(wealthAccountMapper.selectById(200L)).thenReturn(account);
        when(tradeOrderMapper.selectById(100L)).thenReturn(originalOrder);
        when(tradeOrderMapper.selectOne(any())).thenReturn(null);
        when(tradeOrderItemMapper.selectById(101L)).thenReturn(originalItem);
        mockEvidence(record, originalItem, replacementFund);
        when(tradeOrderMapper.insert(any(TradeOrder.class))).thenAnswer(invocation -> {
            TradeOrder order = invocation.getArgument(0);
            order.setId(500L);
            return 1;
        });
        when(tradeOrderItemMapper.insert(any(TradeOrderItem.class))).thenAnswer(invocation -> {
            TradeOrderItem item = invocation.getArgument(0);
            item.setId(501L);
            return 1;
        });
        when(tradeOrderMapper.selectById(500L)).thenAnswer(inv -> {
            TradeOrder r = new TradeOrder(); r.setId(500L); r.setOrderType("ERROR_RETRY"); r.setErrorRecordId(300L); return r;
        });
        when(errorTradeRecordMapper.updateById(any(ErrorTradeRecord.class))).thenReturn(1);
        when(errorHandlingTaskMapper.updateById(any(ErrorHandlingTask.class))).thenReturn(1);

        Long newOrderId = errorHandlingService.resubmit(1L);

        assertEquals(500L, newOrderId);
        ArgumentCaptor<TradeOrder> orderCaptor = ArgumentCaptor.forClass(TradeOrder.class);
        verify(tradeOrderMapper).insert(orderCaptor.capture());
        assertEquals("ERROR_RETRY", orderCaptor.getValue().getOrderType());

        ArgumentCaptor<ErrorHandlingTask> errorCaptor = ArgumentCaptor.forClass(ErrorHandlingTask.class);
        verify(errorHandlingTaskMapper).updateById(errorCaptor.capture());
        assertEquals("RESUBMITTED", errorCaptor.getValue().getStatus());
        verify(tradeOrderService).submitOrder(500L);
    }

    @Test
    void createRetryOrderUsesRemainingFailedAmountAfterPartialSettlement() {
        Fund originalFund = new Fund();
        originalFund.setId(8L);
        originalFund.setStatus(1);
        originalFund.setRiskLevel(3);
        originalFund.setFundType("BOND");

        WealthAccount account = new WealthAccount();
        account.setId(200L);
        account.setStatus("ACTIVE");
        account.setTotalAsset(new BigDecimal("100000.00"));

        TradeOrder originalOrder = new TradeOrder();
        originalOrder.setId(100L);
        originalOrder.setTaskId(10L);
        originalOrder.setProductId(1L);
        originalOrder.setWealthAccountId(200L);

        TradeOrderItem originalItem = new TradeOrderItem();
        originalItem.setId(101L);
        originalItem.setDirection("BUY");
        originalItem.setAmount(new BigDecimal("10000.00"));

        DeliveryOrder partialDelivery = new DeliveryOrder();
        partialDelivery.setId(700L);
        partialDelivery.setOrderItemId(101L);
        partialDelivery.setResult("PARTIAL_SUCCESS");
        partialDelivery.setConfirmedAmount(new BigDecimal("6000.00"));

        ErrorTradeRecord record = new ErrorTradeRecord();
        record.setId(300L);
        record.setSettlementId(700L);
        record.setOrderId(100L);
        record.setOrderDetailId(101L);
        record.setAccountId(200L);
        record.setOriginalFundId(8L);
        record.setFailedAmount(new BigDecimal("4000.00"));
        record.setHandleStatus("OPEN");

        when(errorTradeRecordMapper.selectByIdForUpdate(300L)).thenReturn(record);
        when(fundMapper.selectById(8L)).thenReturn(originalFund);
        when(wealthAccountMapper.selectById(200L)).thenReturn(account);
        when(tradeOrderMapper.selectById(100L)).thenReturn(originalOrder);
        when(tradeOrderMapper.selectOne(any())).thenReturn(null);
        when(tradeOrderItemMapper.selectById(101L)).thenReturn(originalItem);
        mockEvidence(record, originalItem, originalFund);
        when(tradeOrderMapper.insert(any(TradeOrder.class))).thenAnswer(invocation -> {
            TradeOrder order = invocation.getArgument(0);
            order.setId(500L);
            return 1;
        });
        when(tradeOrderItemMapper.insert(any(TradeOrderItem.class))).thenAnswer(invocation -> {
            TradeOrderItem item = invocation.getArgument(0);
            item.setId(501L);
            return 1;
        });

        Long retryOrderId = errorHandlingService.createRetryOrder(300L, null);

        assertEquals(500L, retryOrderId);
        ArgumentCaptor<TradeOrderItem> itemCaptor = ArgumentCaptor.forClass(TradeOrderItem.class);
        verify(tradeOrderItemMapper).insert(itemCaptor.capture());
        assertEquals(new BigDecimal("4000.000000"), itemCaptor.getValue().getAmount());
    }

    @Test
    void createRetryOrderLinksExistingActiveRetryAndRestoresRetryCreatedStatus() {
        Fund originalFund = new Fund();
        originalFund.setId(8L);
        originalFund.setStatus(1);
        originalFund.setRiskLevel(3);
        originalFund.setFundType("BOND");

        WealthAccount account = new WealthAccount();
        account.setId(200L);
        account.setStatus("ACTIVE");
        account.setTotalAsset(new BigDecimal("100000.00"));

        TradeOrder originalOrder = new TradeOrder();
        originalOrder.setId(100L);
        originalOrder.setTaskId(10L);
        originalOrder.setProductId(1L);
        originalOrder.setWealthAccountId(200L);

        TradeOrderItem originalItem = new TradeOrderItem();
        originalItem.setId(101L);
        originalItem.setDirection("BUY");
        originalItem.setAmount(new BigDecimal("10000.00"));

        TradeOrder activeRetry = new TradeOrder();
        activeRetry.setId(500L);
        activeRetry.setOrderNo("ER202606260007");
        activeRetry.setStatus("CREATED");

        ErrorTradeRecord record = new ErrorTradeRecord();
        record.setId(300L);
        record.setOrderId(100L);
        record.setOrderDetailId(101L);
        record.setAccountId(200L);
        record.setOriginalFundId(8L);
        record.setFailedAmount(new BigDecimal("4000.00"));
        record.setHandleStatus("OPEN");

        when(errorTradeRecordMapper.selectByIdForUpdate(300L)).thenReturn(record);
        when(fundMapper.selectById(8L)).thenReturn(originalFund);
        when(wealthAccountMapper.selectById(200L)).thenReturn(account);
        when(tradeOrderMapper.selectById(100L)).thenReturn(originalOrder);
        when(tradeOrderItemMapper.selectById(101L)).thenReturn(originalItem);
        when(tradeOrderMapper.selectOne(any())).thenReturn(activeRetry);
        when(errorTradeRecordMapper.updateById(any(ErrorTradeRecord.class))).thenReturn(1);

        Long retryOrderId = errorHandlingService.createRetryOrder(300L, null);

        assertEquals(500L, retryOrderId);
        ArgumentCaptor<ErrorTradeRecord> recordCaptor = ArgumentCaptor.forClass(ErrorTradeRecord.class);
        verify(errorTradeRecordMapper).updateById(recordCaptor.capture());
        assertEquals(500L, recordCaptor.getValue().getRetryOrderId());
        assertEquals("RETRY_ORDER_CREATED", recordCaptor.getValue().getHandleStatus());
        verify(errorTradeHandleLogMapper).insert(any(com.example.advisor.trade.entity.ErrorTradeHandleLog.class));
        verify(tradeOrderMapper, never()).insert(any(TradeOrder.class));
    }

    @Test
    void createRetryOrderConvertsDuplicateBusinessKeyToConflict() {
        Fund originalFund = new Fund();
        originalFund.setId(8L);
        originalFund.setStatus(1);
        originalFund.setRiskLevel(3);
        originalFund.setFundType("BOND");

        WealthAccount account = new WealthAccount();
        account.setId(200L);
        account.setStatus("ACTIVE");
        account.setTotalAsset(new BigDecimal("100000.00"));

        TradeOrder originalOrder = new TradeOrder();
        originalOrder.setId(100L);
        originalOrder.setTaskId(10L);
        originalOrder.setProductId(1L);
        originalOrder.setWealthAccountId(200L);

        TradeOrderItem originalItem = new TradeOrderItem();
        originalItem.setId(101L);
        originalItem.setDirection("BUY");
        originalItem.setAmount(new BigDecimal("10000.00"));

        ErrorTradeRecord record = new ErrorTradeRecord();
        record.setId(300L);
        record.setSettlementId(700L);
        record.setOrderId(100L);
        record.setOrderDetailId(101L);
        record.setAccountId(200L);
        record.setOriginalFundId(8L);
        record.setFailedAmount(new BigDecimal("4000.00"));
        record.setHandleStatus("OPEN");

        when(errorTradeRecordMapper.selectByIdForUpdate(300L)).thenReturn(record);
        when(fundMapper.selectById(8L)).thenReturn(originalFund);
        when(wealthAccountMapper.selectById(200L)).thenReturn(account);
        when(tradeOrderMapper.selectById(100L)).thenReturn(originalOrder);
        when(tradeOrderMapper.selectOne(any())).thenReturn(null);
        when(tradeOrderItemMapper.selectById(101L)).thenReturn(originalItem);
        mockEvidence(record, originalItem, originalFund);
        when(tradeOrderMapper.insert(any(TradeOrder.class))).thenThrow(new DuplicateKeyException("dup"));

        BusinessException exception = assertThrows(BusinessException.class,
                () -> errorHandlingService.createRetryOrder(300L, null));

        assertEquals(409, exception.getCode());
        verify(tradeOrderItemMapper, never()).insert(any(TradeOrderItem.class));
    }

    @Test
    void resolvedErrorCannotCreateRetryOrder() {
        ErrorTradeRecord record = new ErrorTradeRecord();
        record.setId(301L);
        record.setHandleStatus("RESOLVED");
        when(errorTradeRecordMapper.selectByIdForUpdate(301L)).thenReturn(record);

        BusinessException exception = assertThrows(BusinessException.class,
                () -> errorHandlingService.createRetryOrder(301L, null));

        assertEquals(400, exception.getCode());
        verify(tradeOrderMapper, never()).insert(any(TradeOrder.class));
    }

    @Test
    void resubmitWithInvalidStatusThrowsBusinessException() {
        ErrorHandlingTask errorTask = new ErrorHandlingTask();
        errorTask.setId(2L);
        errorTask.setStatus("PENDING");
        when(errorHandlingTaskMapper.selectById(2L)).thenReturn(errorTask);

        BusinessException exception = assertThrows(BusinessException.class, () -> errorHandlingService.resubmit(2L));

        assertEquals(400, exception.getCode());
    }

    @Test
    void rejectsWrongTypeEvenAtLowerRiskOnSelectValidateAndRetryIncludingPriorSelection() {
        ErrorTradeRecord record = openRecord();
        when(errorTradeRecordMapper.selectByIdForUpdate(300L)).thenReturn(record);
        when(errorTradeRecordMapper.selectById(300L)).thenReturn(record);
        when(fundMapper.selectById(8L)).thenReturn(fund(8, "债券型-混合二级", 3));
        Fund other = fund(9, "混合型-平衡", 2);
        when(fundMapper.selectById(9L)).thenReturn(other);
        WealthAccount account = new WealthAccount();
        account.setStatus("ACTIVE");
        when(wealthAccountMapper.selectById(200L)).thenReturn(account);
        ErrorTradeActionRequest action = new ErrorTradeActionRequest();
        action.setReplacementFundId(9L);
        assertTrue(assertThrows(BusinessException.class, () -> errorHandlingService.selectReplacement(300L, action))
                .getMessage().contains("同类"));
        assertEquals("BLOCKED", errorHandlingService.validatePlan(300L, action).getStatus());
        assertThrows(BusinessException.class, () -> errorHandlingService.createRetryOrder(300L, action));
        record.setReplacementFundId(9L);
        record.setHandleStatus("REPLACEMENT_SELECTED");
        assertThrows(BusinessException.class, () -> errorHandlingService.createRetryOrder(300L, null));
        other.setFundType("   ");
        assertThrows(BusinessException.class, () -> errorHandlingService.selectReplacement(300L, action));
        verify(tradeOrderMapper, never()).insert(any(TradeOrder.class));
        verify(errorTradeRecordMapper, never()).updateById(any(ErrorTradeRecord.class));
    }

    @Test
    void higherRiskAndSuspendedCandidatesCannotPassSelectionValidationOrCreation() {
        var record = openRecord();
        when(errorTradeRecordMapper.selectByIdForUpdate(300L)).thenReturn(record);
        when(errorTradeRecordMapper.selectById(300L)).thenReturn(record);
        when(fundMapper.selectById(8L)).thenReturn(fund(8, "BOND", 2));
        var account = new WealthAccount();
        account.setStatus("ACTIVE");
        when(wealthAccountMapper.selectById(200L)).thenReturn(account);
        var restricted = fund(9, "BOND", 4);
        when(fundMapper.selectById(9L)).thenReturn(restricted);
        var action = new ErrorTradeActionRequest();
        action.setReplacementFundId(9L);
        for (String cause : List.of("风险等级", "不可交易")) {
            assertTrue(assertThrows(BusinessException.class, () -> errorHandlingService.selectReplacement(300L, action)).getMessage().contains(cause));
            var report = errorHandlingService.validatePlan(300L, action);
            assertEquals("BLOCKED", report.getStatus());
            assertTrue(report.getReasons().stream().anyMatch(reason -> reason.contains(cause)));
            assertTrue(assertThrows(BusinessException.class, () -> errorHandlingService.createRetryOrder(300L, action)).getMessage().contains(cause));
            restricted.setRiskLevel(2);
            restricted.setStatus(0);
        }
        verify(tradeOrderMapper, never()).insert(any(TradeOrder.class));
        verify(errorTradeRecordMapper, never()).updateById(any(ErrorTradeRecord.class));
    }

    @Test
    void emptyRefreshDoesNotChangeStatusAndStaleCandidateCannotLeak() {
        ErrorTradeRecord record = openRecord();
        when(errorTradeRecordMapper.selectByIdForUpdate(300L)).thenReturn(record);
        when(fundMapper.selectById(8L)).thenReturn(fund(8, "BOND", 2));
        Fund other = fund(9, "MIXED", 2);
        Fund suspended = fund(10, "BOND", 2);
        suspended.setStatus(0);
        when(fundMapper.selectList(any())).thenReturn(List.of(other, suspended, fund(11, "BOND", 4)));
        ErrorTradeReplacementCandidate stale = new ErrorTradeReplacementCandidate();
        stale.setCandidateFundId(9L);
        stale.setTypeMatch(true);
        when(candidateMapper.selectList(any())).thenReturn(List.of(stale));
        when(fundMapper.selectBatchIds(any())).thenReturn(List.of(other));
        assertTrue(errorHandlingService.refreshCandidates(300L).isEmpty());
        verify(candidateMapper, never()).insert(any(ErrorTradeReplacementCandidate.class));
        assertEquals("OPEN", record.getHandleStatus());
        verify(errorTradeRecordMapper, never()).updateById(any(ErrorTradeRecord.class));
    }

    private static ErrorTradeRecord openRecord() {
        ErrorTradeRecord record = new ErrorTradeRecord();
        record.setId(300L);
        record.setAccountId(200L);
        record.setOriginalFundId(8L);
        record.setHandleStatus("OPEN");
        return record;
    }

    private static Fund fund(long id, String type, int risk) {
        Fund fund = new Fund();
        fund.setId(id);
        fund.setFundType(type);
        fund.setRiskLevel(risk);
        fund.setStatus(1);
        return fund;
    }

    private void mockEvidence(ErrorTradeRecord record, TradeOrderItem line, Fund target) {
        target.setLatestNav(new BigDecimal("2.00"));
        when(errorTradeRecordMapper.originalEvidence(record.getId())).thenAnswer(inv -> {
            var evidence = new com.example.advisor.trade.dto.RetrySummary();
            evidence.setOriginalAmount(line.getAmount());
            evidence.setFailedAmount(record.getFailedAmount());
            evidence.setFirstAmount(line.getAmount().subtract(record.getFailedAmount()));
            return evidence;
        });
    }
}
