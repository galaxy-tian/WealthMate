package com.example.advisor.trade.controller;

import com.example.advisor.auth.dto.UserInfoResponse;
import com.example.advisor.auth.service.AuthService;
import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.trade.dto.LedgerTraceResponse;
import com.example.advisor.trade.dto.TraceCoverage;
import com.example.advisor.trade.dto.PositionChangeLogQueryRequest;
import com.example.advisor.trade.dto.ReconciliationIssueQueryRequest;
import com.example.advisor.trade.dto.ReconciliationSummaryResponse;
import com.example.advisor.trade.entity.PositionChangeLog;
import com.example.advisor.trade.entity.TradeReconciliationIssue;
import com.example.advisor.trade.service.LedgerTraceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Locale;
import java.util.Set;

@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/operation")
public class LedgerTraceController {

    private static final Set<String> OPERATION_ROLES = Set.of(
            "ADMIN", "OPERATION", "OPERATOR", "TRADE_OPERATOR", "AUDITOR"
    );

    private final LedgerTraceService ledgerTraceService;
    private final AuthService authService;

    @GetMapping("/reconciliation/coverage")
    public ApiResponse<TraceCoverage> getCoverage(@RequestHeader(value = "Authorization", required = false) String authorization,
                                                   @RequestParam String accountNo,
                                                   @RequestParam(defaultValue = "1") int pageNo,
                                                   @RequestParam(defaultValue = "10") int pageSize,
                                                   @RequestParam(defaultValue = "false") boolean includeTestData) {
        requireOperationRole(authorization);
        return ApiResponse.ok(ledgerTraceService.getCoverage(accountNo, pageNo, pageSize, includeTestData));
    }

    @GetMapping("/reconciliation/summary")
    public ApiResponse<ReconciliationSummaryResponse> getSummary(@RequestHeader(value = "Authorization", required = false) String authorization,
                                                                 @RequestParam(defaultValue = "false") boolean includeTestData) {
        requireOperationRole(authorization);
        return ApiResponse.ok(ledgerTraceService.getSummary(includeTestData));
    }

    @GetMapping("/trades/{id}/ledger-trace")
    public ApiResponse<LedgerTraceResponse> getTradeTrace(@RequestHeader(value = "Authorization", required = false) String authorization,
                                                          @PathVariable Long id,
                                                          @RequestParam(defaultValue = "false") boolean includeTestData) {
        requireOperationRole(authorization);
        return ApiResponse.ok(ledgerTraceService.getTradeTrace(id, null, null, includeTestData));
    }

    @GetMapping("/trades/ledger-trace")
    public ApiResponse<LedgerTraceResponse> queryTradeTrace(@RequestHeader(value = "Authorization", required = false) String authorization,
                                                            @RequestParam(required = false) Long tradeOrderId,
                                                            @RequestParam(required = false) String orderNo,
                                                            @RequestParam(required = false) String businessKey,
                                                            @RequestParam(defaultValue = "false") boolean includeTestData) {
        requireOperationRole(authorization);
        return ApiResponse.ok(ledgerTraceService.getTradeTrace(tradeOrderId, orderNo, businessKey, includeTestData));
    }

    @GetMapping("/settlements/{id}/ledger-trace")
    public ApiResponse<LedgerTraceResponse> getSettlementTrace(@RequestHeader(value = "Authorization", required = false) String authorization,
                                                               @PathVariable Long id,
                                                               @RequestParam(defaultValue = "false") boolean includeTestData) {
        requireOperationRole(authorization);
        return ApiResponse.ok(ledgerTraceService.getDeliveryTrace(id, null, includeTestData));
    }

    @GetMapping("/settlements/ledger-trace")
    public ApiResponse<LedgerTraceResponse> querySettlementTrace(@RequestHeader(value = "Authorization", required = false) String authorization,
                                                                 @RequestParam(required = false) Long deliveryOrderId,
                                                                 @RequestParam(required = false) String deliveryNo,
                                                                 @RequestParam(defaultValue = "false") boolean includeTestData) {
        requireOperationRole(authorization);
        return ApiResponse.ok(ledgerTraceService.getDeliveryTrace(deliveryOrderId, deliveryNo, includeTestData));
    }

    @GetMapping({"/positions/change-logs", "/position-change-logs"})
    public ApiResponse<PageResult<PositionChangeLog>> searchPositionChanges(@RequestHeader(value = "Authorization", required = false) String authorization,
                                                                            @Valid PositionChangeLogQueryRequest request) {
        requireOperationRole(authorization);
        return ApiResponse.ok(ledgerTraceService.searchPositionChanges(request));
    }

    @GetMapping("/reconciliation/issues")
    public ApiResponse<PageResult<TradeReconciliationIssue>> searchIssues(@RequestHeader(value = "Authorization", required = false) String authorization,
                                                                          @Valid ReconciliationIssueQueryRequest request) {
        requireOperationRole(authorization);
        return ApiResponse.ok(ledgerTraceService.searchIssues(request));
    }

    @GetMapping("/reconciliation/issues/{issueCode}")
    public ApiResponse<TradeReconciliationIssue> getIssue(@RequestHeader(value = "Authorization", required = false) String authorization,
                                                          @PathVariable String issueCode,
                                                          @RequestParam(defaultValue = "false") boolean includeTestData) {
        requireOperationRole(authorization);
        return ApiResponse.ok(ledgerTraceService.getIssue(issueCode, includeTestData));
    }

    private void requireOperationRole(String authorization) {
        UserInfoResponse user = authService.getUserInfo(authorization, null);
        boolean allowed = user.getRoles() != null && user.getRoles().stream()
                .map(role -> role == null ? "" : role.trim().toUpperCase(Locale.ROOT))
                .anyMatch(OPERATION_ROLES::contains);
        if (!allowed) {
            throw new BusinessException(403, "当前账号没有访问交易对账的权限");
        }
    }
}
