package com.example.advisor.ai.controller;

import com.example.advisor.ai.dto.PortfolioDiagnosisResponse;
import com.example.advisor.ai.service.AiStructuredAnalysisService;
import com.example.advisor.ai.service.PortfolioDiagnosisService;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.common.exception.GlobalExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class PortfolioDiagnosisControllerTest {

    @Mock
    private PortfolioDiagnosisService portfolioDiagnosisService;
    @Mock
    private AiStructuredAnalysisService structuredAnalysisService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new PortfolioDiagnosisController(portfolioDiagnosisService, structuredAnalysisService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void diagnoseIgnoresFrontendIdentityParameters() throws Exception {
        PortfolioDiagnosisResponse response = new PortfolioDiagnosisResponse();
        response.getAccountSummary().setHoldingCount(2);
        response.getAccountSummary().setTotalAsset(new BigDecimal("100.00"));
        when(portfolioDiagnosisService.diagnose("Bearer fake-login-token")).thenReturn(response);

        mockMvc.perform(get("/api/client/ai/portfolio-diagnosis")
                        .header("Authorization", "Bearer fake-login-token")
                        .param("customerId", "999")
                        .param("userId", "888")
                        .param("accountId", "777")
                        .param("portfolioId", "666"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.accountSummary.holdingCount").value(2))
                .andExpect(jsonPath("$.data.accountSummary.totalAsset").value(100.00));

        verify(portfolioDiagnosisService).diagnose(eq("Bearer fake-login-token"));
    }

    @Test
    void unauthenticatedRequestUsesUnifiedAuthError() throws Exception {
        when(portfolioDiagnosisService.diagnose((String) null))
                .thenThrow(new BusinessException(401, "未登录，请先登录"));

        mockMvc.perform(get("/api/client/ai/portfolio-diagnosis"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value(401))
                .andExpect(jsonPath("$.message").value("未登录，请先登录"));
    }
}
