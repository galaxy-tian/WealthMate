package com.example.advisor.trade.service.impl;

import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.trade.dto.ReconciliationSummaryResponse;
import com.example.advisor.trade.entity.DeliveryOrder;
import com.example.advisor.trade.entity.PositionChangeLog;
import com.example.advisor.trade.entity.TradeOrder;
import com.example.advisor.trade.entity.TradeReconciliationIssue;
import com.example.advisor.trade.entity.TransactionFlow;
import com.example.advisor.trade.entity.WealthAccount;
import com.example.advisor.trade.mapper.DeliveryOrderMapper;
import com.example.advisor.trade.mapper.ErrorTradeRecordMapper;
import com.example.advisor.trade.mapper.FeeDetailMapper;
import com.example.advisor.trade.mapper.PositionChangeLogMapper;
import com.example.advisor.trade.mapper.TradeOrderMapper;
import com.example.advisor.trade.mapper.TradeReconciliationIssueMapper;
import com.example.advisor.trade.mapper.TransactionFlowMapper;
import com.example.advisor.trade.mapper.WealthAccountAssetMapper;
import com.example.advisor.trade.mapper.WealthAccountMapper;
import org.junit.jupiter.api.Test;
import com.example.advisor.trade.dto.TraceCoverage;
import com.example.advisor.trade.dto.ReconciliationIssueQueryRequest;
import java.time.LocalDateTime;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LedgerTraceServiceImplTest {

    @Mock
    private TradeOrderMapper tradeOrderMapper;
    @Mock
    private DeliveryOrderMapper deliveryOrderMapper;
    @Mock
    private ErrorTradeRecordMapper errorTradeRecordMapper;
    @Mock
    private TransactionFlowMapper transactionFlowMapper;
    @Mock
    private FeeDetailMapper feeDetailMapper;
    @Mock
    private PositionChangeLogMapper positionChangeLogMapper;
    @Mock
    private TradeReconciliationIssueMapper issueMapper;
    @Mock
    private WealthAccountMapper wealthAccountMapper;
    @Mock
    private WealthAccountAssetMapper wealthAccountAssetMapper;

    @InjectMocks
    private LedgerTraceServiceImpl ledgerTraceService;

    @Test
    void err062IssueRemainsPendingManualEvidence() {
        TradeReconciliationIssue issue = issue("ERR-062", 78L,
                "HISTORICAL_LINKAGE_CONFLICT,CASH_EVIDENCE_UNPROVEN");
        when(issueMapper.selectOne(any())).thenReturn(issue);
        when(wealthAccountMapper.selectById(78L)).thenReturn(account(78L, false));

        TradeReconciliationIssue result = ledgerTraceService.getIssue("err-062");

        assertEquals("ERR-062", result.getIssueCode());
        assertEquals("P0", result.getRiskLevel());
        assertEquals("PENDING_MANUAL_EVIDENCE", result.getStatus());
        assertNotEquals("RESOLVED", result.getStatus());
        assertTrue(result.getBlockingReasons().contains("HISTORICAL_LINKAGE_CONFLICT"));
        assertTrue(result.getBlockingReasons().contains("CASH_EVIDENCE_UNPROVEN"));
    }

    @Test
    void err063IssueRemainsPendingManualEvidence() {
        TradeReconciliationIssue issue = issue("ERR-063", 80L,
                "HISTORICAL_LINKAGE_CONFLICT,CASH_EVIDENCE_UNPROVEN");
        when(issueMapper.selectOne(any())).thenReturn(issue);
        when(wealthAccountMapper.selectById(80L)).thenReturn(account(80L, false));

        TradeReconciliationIssue result = ledgerTraceService.getIssue("ERR-063");

        assertEquals("ERR-063", result.getIssueCode());
        assertEquals(80L, result.getWealthAccountId());
        assertEquals("P0", result.getRiskLevel());
        assertEquals("PENDING_MANUAL_EVIDENCE", result.getStatus());
        assertNotEquals("CLOSED", result.getStatus());
    }

    @Test
    void summaryUsesBackendCountsAndTraceCompleteness() {
        when(issueMapper.selectCount(any())).thenReturn(2L, 2L, 0L, 0L, 2L, 0L);
        when(transactionFlowMapper.countHistoricalMissingTradeFlows(false)).thenReturn(611L);
        when(feeDetailMapper.countHistoricalMissingTradeFees(false)).thenReturn(270L);
        when(transactionFlowMapper.countNewTraceTotal(false)).thenReturn(4L);
        when(transactionFlowMapper.countNewTraceComplete(false)).thenReturn(3L);

        ReconciliationSummaryResponse summary = ledgerTraceService.getSummary(false);

        assertEquals(2L, summary.getOpenIssueCount());
        assertEquals(2L, summary.getP0IssueCount());
        assertEquals(611L, summary.getHistoricalMissingFlowCount());
        assertEquals(270L, summary.getHistoricalMissingFeeCount());
        assertEquals("75.00", summary.getNewTraceCompleteRate().toPlainString());
    }

    @Test
    void testAccountTraceIsHiddenByDefaultAndVisibleWhenIncluded() {
        TradeOrder order = new TradeOrder();
        order.setId(511L);
        order.setSubmittedAt(LocalDateTime.of(2026, 12, 10, 9, 0));
        order.setWealthAccountId(140L);
        order.setOrderNo("E2E_TRACE_20260615205708_1013");
        order.setBusinessKey("CLIENT:E2E_TRACE_20260615205708_1013");
        when(tradeOrderMapper.selectById(511L)).thenReturn(order);
        when(wealthAccountMapper.selectById(140L)).thenReturn(account(140L, true));

        BusinessException hidden = assertThrows(BusinessException.class,
                () -> ledgerTraceService.getTradeTrace(511L, null, null, false));
        assertEquals(404, hidden.getCode());

        when(deliveryOrderMapper.selectList(any())).thenReturn(java.util.List.of());
        when(transactionFlowMapper.selectList(any())).thenReturn(java.util.List.of());
        when(feeDetailMapper.selectList(any())).thenReturn(java.util.List.of());
        when(positionChangeLogMapper.selectList(any())).thenReturn(java.util.List.of());
        when(wealthAccountAssetMapper.selectList(any())).thenReturn(java.util.List.of());
        when(errorTradeRecordMapper.selectList(any())).thenReturn(java.util.List.of());

        assertEquals(511L, ledgerTraceService.getTradeTrace(511L, null, null, true).getTradeOrder().getId());
    }

    @Test
    void successfulDeliveryTraceReportsCompleteLedgerChainAndRegisteredIssue() {
        DeliveryOrder delivery = delivery(21L, 511L, 140L, "SUCCESS");
        TradeOrder order = tradeOrder(511L, 140L, "CLIENT:TO202606150001");
        TransactionFlow flow = new TransactionFlow();
        flow.setId(31L);
        flow.setStatus("SUCCESS");
        PositionChangeLog position = new PositionChangeLog();
        position.setId(41L);
        when(deliveryOrderMapper.selectById(21L)).thenReturn(delivery);
        when(wealthAccountMapper.selectById(140L)).thenReturn(account(140L, false));
        when(tradeOrderMapper.selectById(511L)).thenReturn(order);
        when(transactionFlowMapper.selectList(any())).thenReturn(List.of(flow));
        when(feeDetailMapper.selectList(any())).thenReturn(List.of());
        when(positionChangeLogMapper.selectList(any())).thenReturn(List.of(position));
        when(wealthAccountAssetMapper.selectList(any())).thenReturn(List.of());
        when(errorTradeRecordMapper.selectList(any())).thenReturn(List.of());
        when(issueMapper.selectCount(any())).thenReturn(1L);

        var response = ledgerTraceService.getDeliveryTrace(21L, null, false);

        assertEquals(21L, response.getDeliveryOrder().getId());
        assertTrue(response.getConsistencyMessages().contains("交割已确认，账务链路完整"));
        assertTrue(response.getConsistencyMessages().contains("该交割存在对账异常登记"));
        assertTrue(response.getChainNodes().stream()
                .anyMatch(node -> "TRANSACTION_FLOW".equals(node.getNodeKey()) && "COMPLETE".equals(node.getStatus())));
    }

    @Test
    void failedDeliveryWithSuccessfulFlowReportsConsistencyRisk() {
        DeliveryOrder delivery = delivery(22L, 512L, 141L, "FAILED");
        TradeOrder order = tradeOrder(512L, 141L, "CLIENT:TO202606150002");
        TransactionFlow flow = new TransactionFlow();
        flow.setStatus("SUCCESS");
        when(deliveryOrderMapper.selectById(22L)).thenReturn(delivery);
        when(wealthAccountMapper.selectById(141L)).thenReturn(account(141L, false));
        when(tradeOrderMapper.selectById(512L)).thenReturn(order);
        when(transactionFlowMapper.selectList(any())).thenReturn(List.of(flow));
        when(feeDetailMapper.selectList(any())).thenReturn(List.of());
        when(positionChangeLogMapper.selectList(any())).thenReturn(List.of());
        when(wealthAccountAssetMapper.selectList(any())).thenReturn(List.of());
        when(errorTradeRecordMapper.selectList(any())).thenReturn(List.of());
        when(issueMapper.selectCount(any())).thenReturn(0L);

        var response = ledgerTraceService.getDeliveryTrace(22L, null, false);

        assertTrue(response.getConsistencyMessages().contains("交割失败，但存在成功资金流水"));
    }

    @Test
    void deliveryTraceRejectsMissingIdentifierAndMissingDelivery() {
        BusinessException missingIdentifier = assertThrows(BusinessException.class,
                () -> ledgerTraceService.getDeliveryTrace(null, " ", false));
        assertEquals(400, missingIdentifier.getCode());

        when(deliveryOrderMapper.selectById(404L)).thenReturn(null);
        BusinessException missingDelivery = assertThrows(BusinessException.class,
                () -> ledgerTraceService.getDeliveryTrace(404L, null, false));
        assertEquals(404, missingDelivery.getCode());
    }

    @Test
    void coverageCountsFlowsAndKeepsOverlappingHistoricalGapsSeparate() {
        WealthAccount a = account(50L, false);
        a.setAccountNo("WA50");
        when(wealthAccountMapper.selectOne(any())).thenReturn(a);
        TraceCoverage data = new TraceCoverage();
        data.setNewTraceTotalCount(10);
        data.setNewTraceCompleteCount(8);
        data.setHistoricalMissingFlowCount(3);
        when(transactionFlowMapper.countCoverage(50L, false)).thenReturn(data);
        when(feeDetailMapper.countMissingFeesByAccount(50L, false)).thenReturn(1L);
        when(transactionFlowMapper.coverageRows(50L, false, 5L, 5)).thenReturn(List.of(new TraceCoverage.Row()));
        TraceCoverage result = ledgerTraceService.getCoverage(" WA50 ", 2, 5, false);
        assertEquals("80.00", result.getNewTraceCompleteRate().toPlainString());
        assertEquals(3, result.getHistoricalMissingFlowCount());
        assertEquals(1, result.getHistoricalMissingFeeCount());
        assertEquals(1, result.getRecords().size());
    }

    @Test
    void emptyVisibleAccountIsDifferentFromMissingAccount() {
        when(wealthAccountMapper.selectOne(any())).thenReturn(account(50L, false)).thenReturn(null);
        when(transactionFlowMapper.countCoverage(50L, false)).thenReturn(new TraceCoverage());
        TraceCoverage result = ledgerTraceService.getCoverage("WA50", 1, 10, false);
        assertEquals(0, result.getNewTraceTotalCount());
        assertEquals(0, result.getNewTraceCompleteCount());
        assertEquals("100.00", result.getNewTraceCompleteRate().toPlainString());
        assertEquals(404, assertThrows(BusinessException.class, () -> ledgerTraceService.getCoverage("WA0", 1, 10, false)).getCode());
        assertEquals(400, assertThrows(BusinessException.class, () -> ledgerTraceService.getCoverage("WA0", 1, 201, false)).getCode());
    }

    @Test
    void rejectsInvertedDiscoveryDates() {
        ReconciliationIssueQueryRequest request = new ReconciliationIssueQueryRequest();
        request.setDiscoveredFrom(LocalDateTime.of(2026, 12, 11, 0, 0));
        request.setDiscoveredTo(request.getDiscoveredFrom().minusSeconds(1));
        assertEquals(400, assertThrows(BusinessException.class, () -> ledgerTraceService.searchIssues(request)).getCode());
    }

    @Test
    void refusesDifferentAccountOnParentOrder() {
        DeliveryOrder d = new DeliveryOrder();
        d.setId(7L);
        d.setWealthAccountId(50L);
        d.setOrderId(8L);
        TradeOrder t = new TradeOrder();
        t.setWealthAccountId(51L);
        when(deliveryOrderMapper.selectById(7L)).thenReturn(d);
        when(wealthAccountMapper.selectById(50L)).thenReturn(account(50L, false));
        when(tradeOrderMapper.selectById(8L)).thenReturn(t);
        assertEquals(409, assertThrows(BusinessException.class, () -> ledgerTraceService.getDeliveryTrace(7L)).getCode());
    }

    @Test
    void failedCashPostingDoesNotProveSuccessfulDelivery() {
        DeliveryOrder d = new DeliveryOrder();
        d.setId(7L);
        d.setWealthAccountId(50L);
        d.setOrderId(8L);
        d.setResult("SUCCESS");
        TradeOrder t = new TradeOrder();
        t.setWealthAccountId(50L);
        TransactionFlow flow = new TransactionFlow();
        flow.setStatus("FAILED");
        when(deliveryOrderMapper.selectById(7L)).thenReturn(d);
        when(wealthAccountMapper.selectById(50L)).thenReturn(account(50L, false));
        when(tradeOrderMapper.selectById(8L)).thenReturn(t);
        when(transactionFlowMapper.selectList(any())).thenReturn(List.of(flow));
        var messages = ledgerTraceService.getDeliveryTrace(7L).getConsistencyMessages();
        assertTrue(messages.contains("交割成功，但未找到成功资金流水"));
        assertTrue(messages.contains("交割成功，但未找到持仓变更日志"));
    }

    private TradeReconciliationIssue issue(String issueCode, Long accountId, String blockingReasons) {
        TradeReconciliationIssue issue = new TradeReconciliationIssue();
        issue.setIssueCode(issueCode);
        issue.setIssueType("HISTORICAL_LINKAGE_CONFLICT");
        issue.setRiskLevel("P0");
        issue.setStatus("PENDING_MANUAL_EVIDENCE");
        issue.setWealthAccountId(accountId);
        issue.setSourceTradeOrderId(364L);
        issue.setSourceDeliveryOrderId(674L);
        issue.setBlockingReasons(blockingReasons);
        issue.setEvidenceLevel("UNPROVEN");
        return issue;
    }

    private WealthAccount account(Long accountId, boolean testData) {
        WealthAccount account = new WealthAccount();
        account.setId(accountId);
        account.setIsTestData(testData);
        return account;
    }

    private TradeOrder tradeOrder(Long orderId, Long accountId, String businessKey) {
        TradeOrder order = new TradeOrder();
        order.setId(orderId);
        order.setWealthAccountId(accountId);
        order.setBusinessKey(businessKey);
        return order;
    }

    private DeliveryOrder delivery(Long deliveryId, Long orderId, Long accountId, String result) {
        DeliveryOrder delivery = new DeliveryOrder();
        delivery.setId(deliveryId);
        delivery.setOrderId(orderId);
        delivery.setWealthAccountId(accountId);
        delivery.setResult(result);
        delivery.setConfirmedAt(LocalDateTime.of(2026, 12, 11, 16, 0));
        return delivery;
    }
}
