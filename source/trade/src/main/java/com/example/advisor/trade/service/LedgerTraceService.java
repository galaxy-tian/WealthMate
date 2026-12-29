package com.example.advisor.trade.service;

import com.example.advisor.common.api.PageResult;
import com.example.advisor.trade.dto.LedgerTraceResponse;
import com.example.advisor.trade.dto.TraceCoverage;
import com.example.advisor.trade.dto.PositionChangeLogQueryRequest;
import com.example.advisor.trade.dto.ReconciliationIssueQueryRequest;
import com.example.advisor.trade.dto.ReconciliationSummaryResponse;
import com.example.advisor.trade.entity.PositionChangeLog;
import com.example.advisor.trade.entity.TradeReconciliationIssue;

public interface LedgerTraceService {

    TraceCoverage getCoverage(String accountNo, int pageNo, int pageSize, boolean includeTestData);

    ReconciliationSummaryResponse getSummary(boolean includeTestData);

    LedgerTraceResponse getTradeTrace(Long tradeOrderId);

    LedgerTraceResponse getTradeTrace(Long tradeOrderId, String orderNo, String businessKey, boolean includeTestData);

    LedgerTraceResponse getDeliveryTrace(Long deliveryOrderId);

    LedgerTraceResponse getDeliveryTrace(Long deliveryOrderId, String deliveryNo, boolean includeTestData);

    PageResult<PositionChangeLog> searchPositionChanges(Long wealthAccountId, Long fundId, Integer pageNo, Integer pageSize);

    PageResult<PositionChangeLog> searchPositionChanges(PositionChangeLogQueryRequest request);

    PageResult<TradeReconciliationIssue> searchIssues(String status, String riskLevel, Integer pageNo, Integer pageSize);

    PageResult<TradeReconciliationIssue> searchIssues(ReconciliationIssueQueryRequest request);

    TradeReconciliationIssue getIssue(String issueCode);

    TradeReconciliationIssue getIssue(String issueCode, boolean includeTestData);
}
