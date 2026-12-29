package com.example.advisor.ai.service.impl;

import com.example.advisor.ai.client.DifyChatClient;
import com.example.advisor.ai.client.DifyChatException;
import com.example.advisor.ai.dto.AiAnalysisResponse;
import com.example.advisor.ai.dto.AiContextSummary;
import com.example.advisor.ai.dto.AiProductComparisonRequest;
import com.example.advisor.ai.dto.DifyChatRequest;
import com.example.advisor.ai.dto.DifyChatResponse;
import com.example.advisor.ai.dto.PortfolioDiagnosisResponse;
import com.example.advisor.ai.dto.PortfolioHoldingSummary;
import com.example.advisor.ai.service.AiAdvisoryAnalysisService;
import com.example.advisor.ai.service.AiRiskContextService;
import com.example.advisor.ai.service.PortfolioDiagnosisService;
import com.example.advisor.auth.dto.AuthenticatedClient;
import com.example.advisor.auth.service.impl.ClientIdentityResolver;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.portfolio.dto.PortfolioProductDetailResponse;
import com.example.advisor.portfolio.service.PortfolioProductService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith({MockitoExtension.class, OutputCaptureExtension.class})
class AiStructuredAnalysisServiceImplTest {

    @Mock
    private ClientIdentityResolver clientIdentityResolver;
    @Mock
    private PortfolioDiagnosisService portfolioDiagnosisService;
    @Mock
    private AiAdvisoryAnalysisService advisoryAnalysisService;
    @Mock
    private AiRiskContextService riskContextService;
    @Mock
    private PortfolioProductService portfolioProductService;
    @Mock
    private DifyChatClient modelClient;

    private AiStructuredAnalysisServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new AiStructuredAnalysisServiceImpl(
                clientIdentityResolver,
                portfolioDiagnosisService,
                advisoryAnalysisService,
                riskContextService,
                portfolioProductService,
                modelClient,
                new ObjectMapper());
        lenient().when(riskContextService.latestFormalValid(any())).thenReturn(Optional.empty());
        lenient().when(riskContextService.toSummary(any())).thenReturn(new AiContextSummary());
    }

    @Test
    void firstPortfolioDiagnosisGeneratesStructuredResult() {
        when(clientIdentityResolver.requireClient("auth")).thenReturn(client(1L));
        when(portfolioDiagnosisService.diagnose(any(AuthenticatedClient.class))).thenReturn(diagnosis());
        when(modelClient.chat(any(DifyChatRequest.class))).thenReturn(modelResponse("model summary", "msg-1"));

        AiAnalysisResponse response = service.portfolioDiagnosis("auth", "req-1");

        assertEquals("model summary", response.getSummary());
        assertEquals("OK", response.getModelStatus());
        assertEquals("msg-1", response.getMessageId());
        verify(modelClient).chat(any(DifyChatRequest.class));
    }

    @Test
    void sameClientRequestIdReturnsCachedResult() {
        when(clientIdentityResolver.requireClient("auth")).thenReturn(client(1L));
        when(portfolioDiagnosisService.diagnose(any(AuthenticatedClient.class))).thenReturn(diagnosis());
        when(modelClient.chat(any(DifyChatRequest.class))).thenReturn(modelResponse("cached summary", "msg-1"));

        AiAnalysisResponse first = service.portfolioDiagnosis("auth", "same-req");
        AiAnalysisResponse second = service.portfolioDiagnosis("auth", "same-req");

        assertEquals(first.getSummary(), second.getSummary());
        assertEquals(first.getMessageId(), second.getMessageId());
        verify(portfolioDiagnosisService, times(1)).diagnose(any(AuthenticatedClient.class));
        verify(modelClient, times(1)).chat(any(DifyChatRequest.class));
    }

    @Test
    void concurrentSameClientRequestIdDoesNotCallModelTwice() throws Exception {
        when(clientIdentityResolver.requireClient("auth")).thenReturn(client(1L));
        when(portfolioDiagnosisService.diagnose(any(AuthenticatedClient.class))).thenReturn(diagnosis());
        CountDownLatch modelEntered = new CountDownLatch(1);
        CountDownLatch releaseModel = new CountDownLatch(1);
        when(modelClient.chat(any(DifyChatRequest.class))).thenAnswer(invocation -> {
            modelEntered.countDown();
            assertTrue(releaseModel.await(2, TimeUnit.SECONDS));
            return modelResponse("concurrent summary", "msg-1");
        });

        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            CompletableFuture<AiAnalysisResponse> first =
                    CompletableFuture.supplyAsync(() -> service.portfolioDiagnosis("auth", "parallel-req"), executor);
            assertTrue(modelEntered.await(2, TimeUnit.SECONDS));
            CompletableFuture<AiAnalysisResponse> second =
                    CompletableFuture.supplyAsync(() -> service.portfolioDiagnosis("auth", "parallel-req"), executor);
            releaseModel.countDown();

            assertEquals("concurrent summary", first.get(3, TimeUnit.SECONDS).getSummary());
            assertEquals("concurrent summary", second.get(3, TimeUnit.SECONDS).getSummary());
        } finally {
            executor.shutdownNow();
        }
        verify(modelClient, times(1)).chat(any(DifyChatRequest.class));
    }

    @Test
    void otherCustomerCannotReuseCachedResult() {
        when(clientIdentityResolver.requireClient("auth-1")).thenReturn(client(1L));
        when(clientIdentityResolver.requireClient("auth-2")).thenReturn(client(2L));
        when(portfolioDiagnosisService.diagnose(any(AuthenticatedClient.class))).thenReturn(diagnosis());
        when(modelClient.chat(any(DifyChatRequest.class)))
                .thenReturn(modelResponse("customer one", "msg-1"))
                .thenReturn(modelResponse("customer two", "msg-2"));

        AiAnalysisResponse first = service.portfolioDiagnosis("auth-1", "same-req");
        AiAnalysisResponse second = service.portfolioDiagnosis("auth-2", "same-req");

        assertNotEquals(first.getSummary(), second.getSummary());
        verify(modelClient, times(2)).chat(any(DifyChatRequest.class));
    }

    @Test
    void modelTimeoutReturnsSafeStatus() {
        when(clientIdentityResolver.requireClient("auth")).thenReturn(client(1L));
        when(portfolioDiagnosisService.diagnose(any(AuthenticatedClient.class))).thenReturn(diagnosis());
        when(modelClient.chat(any(DifyChatRequest.class)))
                .thenThrow(new DifyChatException("model timeout", new RuntimeException("Read timed out")));

        AiAnalysisResponse response = service.portfolioDiagnosis("auth", "timeout-req");

        assertEquals("TIMEOUT", response.getModelStatus());
        assertTrue(response.getSummary().contains("组合诊断"));
    }

    @Test
    void invalidStructuredJsonReturnsSafeFallback() {
        when(clientIdentityResolver.requireClient("auth")).thenReturn(client(1L));
        when(portfolioDiagnosisService.diagnose(any(AuthenticatedClient.class))).thenReturn(diagnosis());
        DifyChatResponse raw = new DifyChatResponse();
        raw.setAnswer("RAW_MODEL_TEXT_SHOULD_NOT_SHOW");
        raw.setMessageId("msg-1");
        when(modelClient.chat(any(DifyChatRequest.class))).thenReturn(raw);

        AiAnalysisResponse response = service.portfolioDiagnosis("auth", "bad-json-req");

        assertEquals("FORMAT_ERROR", response.getModelStatus());
        assertFalse(response.getSummary().contains("RAW_MODEL_TEXT_SHOULD_NOT_SHOW"));
    }

    @Test
    void logsContainTimingButNoSensitiveData(CapturedOutput output) {
        when(clientIdentityResolver.requireClient("auth")).thenReturn(client(1L));
        when(portfolioDiagnosisService.diagnose(any(AuthenticatedClient.class))).thenReturn(diagnosis());
        when(modelClient.chat(any(DifyChatRequest.class))).thenReturn(modelResponse("SECRET_MODEL_TEXT", "msg-1"));

        service.portfolioDiagnosis("auth", "log-req");

        String logs = output.getOut() + output.getErr();
        assertTrue(logs.contains("portfolio diagnosis started"));
        assertTrue(logs.contains("model gateway costMs="));
        assertTrue(logs.contains("parse costMs="));
        assertTrue(logs.contains("portfolio diagnosis generated: costMs="));
        assertFalse(logs.contains("张三"));
        assertFalse(logs.contains("13900000000"));
        assertFalse(logs.contains("SECRET_MODEL_TEXT"));
    }

    @Test
    void productComparisonRequiresTwoToThreeProducts() {
        when(clientIdentityResolver.requireClient("auth")).thenReturn(client(1L));

        BusinessException exception = assertThrows(BusinessException.class,
                () -> service.productComparison("auth", productRequest(101L)));

        assertEquals(400, exception.getCode());
        assertTrue(exception.getMessage().contains("2 到 3"));
    }

    @Test
    void productComparisonRejectsUnlistedProduct() {
        when(clientIdentityResolver.requireClient("auth")).thenReturn(client(1L));
        when(portfolioProductService.getProductDetail(101L))
                .thenReturn(product(101L, "RA2026001", "核心资产均衡组合", "LISTED"));
        when(portfolioProductService.getProductDetail(102L))
                .thenReturn(product(102L, "RA2026002", "全球视野进取组合", "OFFLINE"));

        BusinessException exception = assertThrows(BusinessException.class,
                () -> service.productComparison("auth", productRequest(101L, 102L)));

        assertEquals(404, exception.getCode());
        assertTrue(exception.getMessage().contains("未上架"));
        verify(modelClient, times(0)).chat(any(DifyChatRequest.class));
    }

    @Test
    void productComparisonUsesListedProductsWithoutInternalIdInPrompt() {
        when(clientIdentityResolver.requireClient("auth")).thenReturn(client(1L));
        when(portfolioProductService.getProductDetail(101L))
                .thenReturn(product(101L, "RA2026001", "核心资产均衡组合", "LISTED"));
        when(portfolioProductService.getProductDetail(102L))
                .thenReturn(product(102L, "RA2026002", "全球视野进取组合", "LISTED"));
        ArgumentCaptor<DifyChatRequest> requestCaptor = ArgumentCaptor.forClass(DifyChatRequest.class);
        when(modelClient.chat(requestCaptor.capture())).thenReturn(modelResponse("comparison summary", "msg-c"));

        AiAnalysisResponse response = service.productComparison("auth", productRequest(101L, 102L));

        assertEquals("comparison summary", response.getSummary());
        assertEquals("OK", response.getModelStatus());
        String context = String.valueOf(requestCaptor.getValue().getInputs().get("structured_context"));
        assertTrue(context.contains("产品代码=RA2026001"));
        assertTrue(context.contains("产品代码=RA2026002"));
        assertFalse(context.contains("产品ID="));
        assertFalse(context.contains("101"));
        assertFalse(context.contains("102"));
    }

    private AuthenticatedClient client(Long customerId) {
        return AuthenticatedClient.builder()
                .userId(customerId + 100)
                .customerId(customerId)
                .customerName("张三")
                .mobile("13900000000")
                .build();
    }

    private PortfolioDiagnosisResponse diagnosis() {
        PortfolioDiagnosisResponse response = new PortfolioDiagnosisResponse();
        response.setDataTime(OffsetDateTime.now());
        PortfolioHoldingSummary holding = new PortfolioHoldingSummary();
        holding.setProductName("基金A");
        holding.setMarketValue(new BigDecimal("1000.00"));
        holding.setWeight(new BigDecimal("100.00"));
        response.getHoldings().add(holding);
        response.getRiskSummary().setPortfolioRiskLevel("R4");
        return response;
    }

    private DifyChatResponse modelResponse(String summary, String messageId) {
        DifyChatResponse response = new DifyChatResponse();
        response.setAnswer("{\"summary\":\"" + summary + "\",\"strengths\":[\"结构化\"],\"risks\":[\"波动风险\"],\"actionSuggestions\":[\"保持观察\"]}");
        response.setConversationId("conv-1");
        response.setMessageId(messageId);
        return response;
    }

    private AiProductComparisonRequest productRequest(Long... productIds) {
        AiProductComparisonRequest request = new AiProductComparisonRequest();
        request.setProductIds(List.of(productIds));
        request.setClientRequestId("compare-req");
        return request;
    }

    private PortfolioProductDetailResponse product(Long productId, String productCode, String productName, String status) {
        PortfolioProductDetailResponse product = new PortfolioProductDetailResponse();
        product.setProductId(productId);
        product.setProductCode(productCode);
        product.setProductName(productName);
        product.setRiskLevel("MEDIUM");
        product.setProductType("FOF_PRODUCT");
        product.setInvestmentHorizon("1Y");
        product.setMinHoldingDays(30);
        product.setStatus(status);
        return product;
    }
}
