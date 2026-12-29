package com.example.advisor.trade.controller;

import com.example.advisor.auth.dto.UserInfoResponse;
import com.example.advisor.auth.service.AuthService;
import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.trade.dto.ReconciliationSummaryResponse;
import com.example.advisor.trade.service.LedgerTraceService;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class LedgerTraceControllerTest {

    private final LedgerTraceService ledgerTraceService = mock(LedgerTraceService.class);
    private final AuthService authService = mock(AuthService.class);
    private final LedgerTraceController controller = new LedgerTraceController(ledgerTraceService, authService);

    @Test
    void clientRoleCannotAccessReconciliationSummary() {
        when(authService.getUserInfo("Bearer client-token", null)).thenReturn(UserInfoResponse.builder()
                .roles(List.of("CLIENT"))
                .build());

        BusinessException exception = assertThrows(BusinessException.class,
                () -> controller.getSummary("Bearer client-token", false));

        assertEquals(403, exception.getCode());
    }

    @Test
    void adminRoleCanAccessReconciliationSummary() {
        ReconciliationSummaryResponse summary = new ReconciliationSummaryResponse();
        summary.setP0IssueCount(2L);
        when(authService.getUserInfo("Bearer admin-token", null)).thenReturn(UserInfoResponse.builder()
                .roles(List.of("ADMIN"))
                .build());
        when(ledgerTraceService.getSummary(false)).thenReturn(summary);

        ApiResponse<ReconciliationSummaryResponse> response = controller.getSummary("Bearer admin-token", false);

        assertTrue(response.isSuccess());
        assertEquals(2L, response.getData().getP0IssueCount());
    }

    @Test
    void researchCannotReadAccountCoverage() {
        when(authService.getUserInfo("Bearer research", null)).thenReturn(UserInfoResponse.builder()
                .roles(List.of("RESEARCH")).build());
        assertEquals(403, assertThrows(BusinessException.class,
                () -> controller.getCoverage("Bearer research", "WA50", 1, 10, true)).getCode());
    }
}
