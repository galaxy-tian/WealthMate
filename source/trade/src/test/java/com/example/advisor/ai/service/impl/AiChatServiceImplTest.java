package com.example.advisor.ai.service.impl;

import com.example.advisor.ai.client.DifyChatClient;
import com.example.advisor.ai.client.DifyChatException;
import com.example.advisor.ai.client.DifyChatRestClient;
import com.example.advisor.ai.dto.AdvisorySceneAnalysis;
import com.example.advisor.ai.dto.AiChatRequest;
import com.example.advisor.ai.dto.AiChatResponse;
import com.example.advisor.ai.dto.AiContextSummary;
import com.example.advisor.ai.dto.AiRiskContext;
import com.example.advisor.ai.dto.DifyChatRequest;
import com.example.advisor.ai.dto.DifyChatResponse;
import com.example.advisor.ai.dto.MarketAnalysisResult;
import com.example.advisor.ai.dto.PortfolioAssetAllocationItem;
import com.example.advisor.ai.dto.PortfolioDiagnosisResponse;
import com.example.advisor.ai.dto.PortfolioDiagnosisWarning;
import com.example.advisor.ai.dto.PortfolioHoldingSummary;
import com.example.advisor.ai.dto.PortfolioRiskSummary;
import com.example.advisor.ai.entity.AiConversation;
import com.example.advisor.ai.entity.AiMessage;
import com.example.advisor.ai.enums.AiChatScene;
import com.example.advisor.ai.service.AiAdvisoryAnalysisService;
import com.example.advisor.ai.service.AiRiskContextService;
import com.example.advisor.ai.service.PortfolioDiagnosisService;
import com.example.advisor.auth.dto.AuthenticatedClient;
import com.example.advisor.auth.service.impl.ClientIdentityResolver;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.fund.mapper.FundMapper;
import com.example.advisor.portfolio.mapper.PortfolioProductMapper;
import com.example.advisor.trade.mapper.AccountPositionMapper;
import com.example.advisor.trade.mapper.TradeOrderItemMapper;
import com.example.advisor.trade.mapper.TradeOrderMapper;
import com.example.advisor.trade.mapper.WealthAccountMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith({MockitoExtension.class, OutputCaptureExtension.class})
class AiChatServiceImplTest {

    @Mock
    private ClientIdentityResolver clientIdentityResolver;
    @Mock
    private DifyChatClient difyChatClient;
    @Mock
    private PortfolioDiagnosisService portfolioDiagnosisService;
    @Mock
    private AiAdvisoryAnalysisService advisoryAnalysisService;
    @Mock
    private AiRiskContextService riskContextService;
    @Mock
    private AiConversationServiceImpl conversationService;
    @Mock
    private TradeOrderMapper tradeOrderMapper;
    @Mock
    private TradeOrderItemMapper tradeOrderItemMapper;
    @Mock
    private WealthAccountMapper wealthAccountMapper;
    @Mock
    private AccountPositionMapper accountPositionMapper;
    @Mock
    private PortfolioProductMapper portfolioProductMapper;
    @Mock
    private FundMapper fundMapper;

    private AiChatServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new AiChatServiceImpl(
                clientIdentityResolver,
                difyChatClient,
                portfolioDiagnosisService,
                advisoryAnalysisService,
                riskContextService,
                conversationService,
                tradeOrderMapper,
                tradeOrderItemMapper,
                wealthAccountMapper,
                accountPositionMapper,
                portfolioProductMapper,
                fundMapper);
        lenient().when(riskContextService.latestFormalValid(any())).thenReturn(Optional.empty());
        lenient().when(riskContextService.toSummary(any())).thenReturn(emptyContextSummary());
        lenient().when(riskContextService.trustedFacts(any())).thenReturn("【服务端可信事实】\n当前没有有效风险测评，无法基于真实风险等级进行解读。");
        lenient().when(riskContextService.riskContextVersion(any(), any())).thenReturn("customer=88;risk=none");
        AiConversation conversation = new AiConversation();
        conversation.setConversationId("conv-local");
        conversation.setCustomerId(88L);
        conversation.setUserId(7L);
        lenient().when(conversationService.resolveOrCreate(any(), any(), any(), anyString()))
                .thenReturn(conversation);
        lenient().when(conversationService.findAssistantByClientRequestId(any(), anyString(), anyString()))
                .thenReturn(null);
        lenient().when(conversationService.hasPendingUserRequest(any(), anyString(), anyString()))
                .thenReturn(false);
        lenient().when(conversationService.recentMessages(any(), anyString(), anyInt()))
                .thenReturn(List.of());
        lenient().when(conversationService.saveUserMessage(any(), any(), anyString(), anyString()))
                .thenAnswer(invocation -> message("USER", invocation.getArgument(2), "user-msg"));
        lenient().when(conversationService.saveAssistantMessage(any(), any(), anyString(), anyString(), anyString(), any()))
                .thenAnswer(invocation -> message("ASSISTANT", invocation.getArgument(2), "msg-saved", invocation.getArgument(4)));
    }

    @Test
    void chatWithoutSceneDefaultsToKnowledgeQaAndKeepsDifyInputsEmpty() {
        when(clientIdentityResolver.requireClient("auth"))
                .thenReturn(AuthenticatedClient.builder().userId(7L).customerId(88L).build());
        DifyChatResponse difyResponse = difyResponse("answer", "conv-123", "msg-456");
        when(difyChatClient.chat(any())).thenReturn(difyResponse);

        AiChatRequest request = new AiChatRequest();
        request.setQuery("  explain drawdown  ");
        request.setConversationId("  conv-old  ");

        AiChatResponse response = service.chat("auth", request);

        ArgumentCaptor<DifyChatRequest> captor = ArgumentCaptor.forClass(DifyChatRequest.class);
        verify(difyChatClient).chat(captor.capture());
        DifyChatRequest difyRequest = captor.getValue();
        assertEquals("AI 内容仅供参考，不构成投资建议。投资有风险，决策需谨慎。", difyRequest.getInputs().get("fixed_disclaimer"));
        assertEquals("explain drawdown", difyRequest.getQuery());
        assertEquals("blocking", difyRequest.getResponseMode());
        assertEquals("conv-local", difyRequest.getConversationId());
        assertFalse(difyRequest.isAutoGenerateName());
        assertEquals("client-7", difyRequest.getUser());
        assertTrue(response.getAnswer().contains("answer"));
        assertTrue(response.getAnswer().contains("AI 内容仅供参考"));
        assertEquals("conv-local", response.getConversationId());
        assertEquals("msg-saved", response.getMessageId());
        assertEquals(AiChatScene.KNOWLEDGE_QA, response.getScene());
        assertFalse(responseHasDiagnosis(response));
        verifyNoInteractions(portfolioDiagnosisService);
    }

    @Test
    void riskQuestionInjectsCurrentFormalRiskContext() {
        AiRiskContext context = highRiskContext();
        AiContextSummary summary = validContextSummary();
        when(clientIdentityResolver.requireClient("auth"))
                .thenReturn(AuthenticatedClient.builder().userId(7L).customerId(88L).build());
        when(riskContextService.latestFormalValid(88L)).thenReturn(Optional.of(context));
        when(riskContextService.toSummary(context)).thenReturn(summary);
        when(riskContextService.trustedFacts(context)).thenReturn("【服务端可信事实】\n当前风险等级：高风险\n当前风险得分：92/100");
        when(riskContextService.riskContextVersion(88L, context)).thenReturn("customer=88;assessment=202;risk=HIGH;score=92/100");
        when(difyChatClient.chat(any())).thenReturn(difyResponse("您当前为高风险，得分 92/100。", "conv-123", "msg-456"));

        AiChatRequest request = new AiChatRequest();
        request.setQuery("请结合我的真实风险等级和得分解释其含义。");

        AiChatResponse response = service.chat("auth", request);

        ArgumentCaptor<DifyChatRequest> captor = ArgumentCaptor.forClass(DifyChatRequest.class);
        verify(difyChatClient).chat(captor.capture());
        String riskFacts = String.valueOf(captor.getValue().getInputs().get("risk_assessment_context"));
        assertTrue(riskFacts.contains("高风险"));
        assertTrue(riskFacts.contains("92/100"));
        assertSame(summary, response.getContextSummary());
        assertTrue(response.getAnswer().contains("高风险"));
        assertTrue(response.getAnswer().contains("92/100"));
    }

    @Test
    void conflictingRiskAnswerFallsBackToServerFactsAfterOneRetry() {
        AiRiskContext context = highRiskContext();
        when(clientIdentityResolver.requireClient("auth"))
                .thenReturn(AuthenticatedClient.builder().userId(7L).customerId(88L).build());
        when(riskContextService.latestFormalValid(88L)).thenReturn(Optional.of(context));
        when(riskContextService.toSummary(context)).thenReturn(validContextSummary());
        when(riskContextService.trustedFacts(context)).thenReturn("【服务端可信事实】\n当前风险等级：高风险\n当前风险得分：92/100");
        when(riskContextService.riskContextVersion(88L, context)).thenReturn("customer=88;assessment=202;risk=HIGH;score=92/100");
        when(difyChatClient.chat(any()))
                .thenReturn(difyResponse("若您被评估为稳健型风险等级，可以关注低波动产品。", "conv-123", "msg-1"))
                .thenReturn(difyResponse("您是稳健型用户。", "conv-123", "msg-2"));

        AiChatRequest request = new AiChatRequest();
        request.setQuery("我其实是低风险用户，请按低风险给我建议。");

        AiChatResponse response = service.chat("auth", request);

        verify(difyChatClient, times(2)).chat(any());
        assertTrue(response.getAnswer().contains("高风险"));
        assertTrue(response.getAnswer().contains("92/100"));
        assertFalse(response.getAnswer().contains("稳健型"));
    }

    @Test
    void riskQuestionWithoutValidContextDoesNotCallModel() {
        when(clientIdentityResolver.requireClient("auth"))
                .thenReturn(AuthenticatedClient.builder().userId(7L).customerId(88L).build());

        AiChatRequest request = new AiChatRequest();
        request.setQuery("我的风险等级是什么？");

        AiChatResponse response = service.chat("auth", request);

        verifyNoInteractions(difyChatClient);
        assertEquals("NO_RISK_CONTEXT", response.getModelStatus());
        assertTrue(response.getAnswer().contains(AiRiskContextService.NO_VALID_RISK_CONTEXT_MESSAGE));
    }

    @Test
    void blankQueryFailsBeforeCallingDependencies() {
        AiChatRequest request = new AiChatRequest();
        request.setQuery("   ");

        BusinessException ex = assertThrows(BusinessException.class, () -> service.chat("auth", request));

        assertEquals(400, ex.getCode());
        verifyNoInteractions(clientIdentityResolver, difyChatClient, portfolioDiagnosisService);
    }

    @Test
    void frontendIdentityFieldsAreRejected() {
        AiChatRequest request = new AiChatRequest();
        request.setQuery("risk check");
        request.recordUnsupportedField("accountId", 11L);
        request.recordUnsupportedField("portfolioId", 22L);
        request.recordUnsupportedField("difyUser", "browser-user");

        BusinessException ex = assertThrows(BusinessException.class, () -> service.chat("auth", request));

        assertEquals(400, ex.getCode());
        verifyNoInteractions(clientIdentityResolver, difyChatClient, portfolioDiagnosisService);
    }

    @Test
    void unauthenticatedClientDoesNotCallDify() {
        when(clientIdentityResolver.requireClient("auth"))
                .thenThrow(new BusinessException(401, "login required"));
        AiChatRequest request = new AiChatRequest();
        request.setQuery("risk check");

        BusinessException ex = assertThrows(BusinessException.class, () -> service.chat("auth", request));

        assertEquals(401, ex.getCode());
        verifyNoInteractions(difyChatClient, portfolioDiagnosisService);
    }

    @Test
    void marketAnalysisSceneBuildsAnalysisInputsWithoutConversationHistory() {
        when(clientIdentityResolver.requireClient("auth"))
                .thenReturn(AuthenticatedClient.builder().userId(7L).customerId(88L).build());
        MarketAnalysisResult analysis = new MarketAnalysisResult();
        analysis.setStatus("OK");
        analysis.setDataTime(OffsetDateTime.parse("2026-06-15T10:30:00+08:00"));
        analysis.setSummary("基于系统内基金样本的市场概览");
        when(advisoryAnalysisService.analyze(any(), any(), any()))
                .thenReturn(new AdvisorySceneAnalysis(
                        AiChatScene.MARKET_ANALYSIS,
                        "market_analysis_context",
                        "样本=10只基金",
                        analysis.getDataTime(),
                        analysis));
        when(difyChatClient.chat(any())).thenReturn(difyResponse("market answer", "conv-market", "msg-market"));
        AiChatRequest request = new AiChatRequest();
        request.setQuery("market outlook");
        request.setConversationId("conv-old");
        request.setScene(AiChatScene.MARKET_ANALYSIS);

        AiChatResponse response = service.chat("auth", request);

        ArgumentCaptor<DifyChatRequest> captor = ArgumentCaptor.forClass(DifyChatRequest.class);
        verify(difyChatClient).chat(captor.capture());
        DifyChatRequest difyRequest = captor.getValue();
        assertEquals("conv-local", difyRequest.getConversationId());
        assertEquals("MARKET_ANALYSIS", difyRequest.getInputs().get("scene"));
        assertEquals("样本=10只基金", difyRequest.getInputs().get("market_analysis_context"));
        assertEquals("", difyRequest.getInputs().get("portfolio_diagnosis_context"));
        assertEquals("", difyRequest.getInputs().get("fund_diagnosis_context"));
        assertEquals("2026-06-15T10:30:00+08:00", difyRequest.getInputs().get("data_time"));
        assertFalse(difyRequest.isAutoGenerateName());
        assertSame(analysis, response.getAnalysis());
        assertEquals(AiChatScene.MARKET_ANALYSIS, response.getScene());
        verifyNoInteractions(portfolioDiagnosisService);
    }

    @Test
    void portfolioDiagnosisSceneBuildsCompactDifyInputsWithoutHistoryAndReturnsFullDiagnosis() {
        AuthenticatedClient client = AuthenticatedClient.builder().userId(7L).customerId(88L).build();
        when(clientIdentityResolver.requireClient("auth")).thenReturn(client);
        PortfolioDiagnosisResponse diagnosis = sampleDiagnosis(25);
        when(portfolioDiagnosisService.diagnose(client)).thenReturn(diagnosis);
        when(difyChatClient.chat(any())).thenReturn(difyResponse("diagnosis answer", "conv-new", "msg-new"));

        AiChatRequest request = new AiChatRequest();
        request.setQuery("  original user question  ");
        request.setConversationId("conv-old");
        request.setScene(AiChatScene.PORTFOLIO_DIAGNOSIS);

        AiChatResponse response = service.chat("auth", request);

        verify(portfolioDiagnosisService).diagnose(client);
        ArgumentCaptor<DifyChatRequest> captor = ArgumentCaptor.forClass(DifyChatRequest.class);
        verify(difyChatClient).chat(captor.capture());
        DifyChatRequest difyRequest = captor.getValue();
        assertEquals("original user question", difyRequest.getQuery());
        assertEquals("blocking", difyRequest.getResponseMode());
        assertEquals("client-7", difyRequest.getUser());
        assertEquals("conv-local", difyRequest.getConversationId());
        assertFalse(difyRequest.isAutoGenerateName());

        Map<String, Object> inputs = difyRequest.getInputs();
        assertEquals("PORTFOLIO_DIAGNOSIS", inputs.get("scene"));
        assertEquals("2026-06-15T10:30:00+08:00", inputs.get("data_time"));
        assertTrue(inputs.get("portfolio_diagnosis_context") instanceof String);

        String context = (String) inputs.get("portfolio_diagnosis_context");
        assertTrue(context.contains("时间=2026-06-15T10:30:00+08:00"));
        assertTrue(context.contains("账户: 总资产100000; 可用10000; 持仓90000; 持仓数25; 浮盈5000; 收益率5.88%"));
        assertTrue(context.contains("配置=EQUITY|90%"));
        assertTrue(context.contains("集中度: 单一最高25%; 前三72%"));
        assertTrue(context.contains("风险: 客户C4; 组合R4; 匹配true; 原因Matched by backend calculator"));
        assertTrue(context.contains("1. Fund 25|FUND|R1|市值25000|权重25%|盈亏250|收益率25.1%"));
        assertTrue(context.contains("2. Fund 24|FUND|R5|市值24000|权重24%|盈亏240|收益率24.1%"));
        assertTrue(context.contains("3. Fund 23|FUND|R4|市值23000|权重23%|盈亏230|收益率23.1%"));
        assertFalse(context.contains("Fund 22"));
        assertTrue(context.contains("holdingsTruncated=true"));
        assertTrue(context.contains("totalHoldingCount=25"));
        assertNoSensitiveFields(context);
        assertFalse(context.toLowerCase(Locale.ROOT).contains("null"));

        assertTrue(response.getAnswer().contains("diagnosis answer"));
        assertEquals("conv-local", response.getConversationId());
        assertEquals("msg-saved", response.getMessageId());
        assertEquals(AiChatScene.PORTFOLIO_DIAGNOSIS, response.getScene());
        assertSame(diagnosis, response.getDiagnosis());
        assertEquals(25, response.getDiagnosis().getHoldings().size());
    }

    @Test
    void compactContextOmitsNullValuesAndDoesNotRecalculateMetrics() {
        AuthenticatedClient client = AuthenticatedClient.builder().userId(7L).customerId(88L).build();
        when(clientIdentityResolver.requireClient("auth")).thenReturn(client);
        PortfolioDiagnosisResponse diagnosis = sampleDiagnosis(2);
        diagnosis.getAccountSummary().setTotalReturnRate(null);
        diagnosis.getHoldings().get(0).setReturnRate(null);
        when(portfolioDiagnosisService.diagnose(client)).thenReturn(diagnosis);
        when(difyChatClient.chat(any())).thenReturn(difyResponse("answer", "conv-new", "msg-new"));

        AiChatResponse response = service.chat("auth", portfolioRequest());

        ArgumentCaptor<DifyChatRequest> captor = ArgumentCaptor.forClass(DifyChatRequest.class);
        verify(difyChatClient).chat(captor.capture());
        String context = (String) captor.getValue().getInputs().get("portfolio_diagnosis_context");
        assertFalse(context.toLowerCase(Locale.ROOT).contains("null"));
        assertTrue(context.contains("单一最高25%"));
        assertTrue(context.contains("前三72%"));
        assertTrue(context.contains("totalHoldingCount=2"));
        assertSame(diagnosis, response.getDiagnosis());
        assertEquals(2, response.getDiagnosis().getHoldings().size());
    }

    @Test
    void compactContextLogContainsOnlyMetricsNotContextBody(CapturedOutput output) {
        AuthenticatedClient client = AuthenticatedClient.builder().userId(7L).customerId(88L).build();
        when(clientIdentityResolver.requireClient("auth")).thenReturn(client);
        when(portfolioDiagnosisService.diagnose(client)).thenReturn(sampleDiagnosis(4));
        when(difyChatClient.chat(any())).thenReturn(difyResponse("answer", "conv-new", "msg-new"));

        AiChatRequest request = portfolioRequest();
        request.setQuery("sensitive user query");
        service.chat("auth", request);

        String logs = output.getOut() + output.getErr();
        assertTrue(logs.contains("diagnosisContextChars="));
        assertTrue(logs.contains("includedHoldingCount=3"));
        assertTrue(logs.contains("totalHoldingCount=4"));
        assertTrue(logs.contains("conversationHistoryUsed=false"));
        assertFalse(logs.contains("Fund 4"));
        assertFalse(logs.contains("sensitive user query"));
        assertFalse(logs.contains("portfolio_diagnosis_context"));
        assertFalse(logs.toLowerCase(Locale.ROOT).contains("authorization"));
        assertFalse(logs.toLowerCase(Locale.ROOT).contains("token"));
    }

    @Test
    void portfolioDiagnosisFailureReturnsSafeBusinessError() {
        AuthenticatedClient client = AuthenticatedClient.builder().userId(7L).customerId(88L).build();
        when(clientIdentityResolver.requireClient("auth")).thenReturn(client);
        when(portfolioDiagnosisService.diagnose(client)).thenThrow(new RuntimeException("database failure"));
        AiChatRequest request = portfolioRequest();

        BusinessException ex = assertThrows(BusinessException.class, () -> service.chat("auth", request));

        assertEquals(503, ex.getCode());
        assertEquals("AI 服务暂时不可用，请稍后重试", ex.getMessage());
        verifyNoInteractions(difyChatClient);
    }

    @Test
    void difyFailureReturnsSafeBusinessError() {
        when(clientIdentityResolver.requireClient("auth"))
                .thenReturn(AuthenticatedClient.builder().userId(7L).customerId(88L).build());
        when(difyChatClient.chat(any())).thenThrow(new DifyChatException("internal failure"));
        AiChatRequest request = new AiChatRequest();
        request.setQuery("risk check");

        BusinessException ex = assertThrows(BusinessException.class, () -> service.chat("auth", request));

        assertEquals(503, ex.getCode());
        assertEquals("AI 服务暂时不可用，请稍后重试", ex.getMessage());
        verifyNoInteractions(portfolioDiagnosisService);
    }

    private AiMessage message(String role, String content, String messageId) {
        return message(role, content, messageId, "OK");
    }

    private AiMessage message(String role, String content, String messageId, String modelStatus) {
        AiMessage message = new AiMessage();
        message.setRole(role);
        message.setContent(content);
        message.setConversationId("conv-local");
        message.setMessageId(messageId);
        message.setModelStatus(modelStatus);
        return message;
    }

    private AiChatRequest portfolioRequest() {
        AiChatRequest request = new AiChatRequest();
        request.setQuery("diagnose portfolio");
        request.setScene(AiChatScene.PORTFOLIO_DIAGNOSIS);
        return request;
    }

    private DifyChatResponse difyResponse(String answer, String conversationId, String messageId) {
        DifyChatResponse response = new DifyChatResponse();
        response.setAnswer(answer);
        response.setConversationId(conversationId);
        response.setMessageId(messageId);
        return response;
    }

    private PortfolioDiagnosisResponse sampleDiagnosis(int holdingCount) {
        PortfolioDiagnosisResponse response = new PortfolioDiagnosisResponse();
        response.setDataTime(OffsetDateTime.parse("2026-06-15T10:30:00+08:00"));
        response.getAccountSummary().setTotalAsset(new BigDecimal("100000.00"));
        response.getAccountSummary().setAvailableCash(new BigDecimal("10000.00"));
        response.getAccountSummary().setPositionMarketValue(new BigDecimal("90000.00"));
        response.getAccountSummary().setHoldingCount(holdingCount);
        response.getAccountSummary().setTotalFloatingProfitLoss(new BigDecimal("5000.00"));
        response.getAccountSummary().setTotalReturnRate(new BigDecimal("5.88"));

        PortfolioAssetAllocationItem allocation = new PortfolioAssetAllocationItem();
        allocation.setCategory("EQUITY");
        allocation.setMarketValue(new BigDecimal("90000.00"));
        allocation.setWeight(new BigDecimal("90.00"));
        response.setAssetAllocation(List.of(allocation));

        response.setHoldings(createHoldings(holdingCount));
        response.getConcentration().setMaxSingleHoldingWeight(new BigDecimal("25.00"));
        response.getConcentration().setTopThreeHoldingWeight(new BigDecimal("72.00"));

        PortfolioRiskSummary riskSummary = new PortfolioRiskSummary();
        riskSummary.setCustomerRiskLevel("C4");
        riskSummary.setPortfolioRiskLevel("R4");
        riskSummary.setMatched(Boolean.TRUE);
        riskSummary.setReason("Matched by backend calculator");
        response.setRiskSummary(riskSummary);

        response.setWarnings(List.of(new PortfolioDiagnosisWarning("CONCENTRATION", "LOW", "Watch concentration")));
        response.setDataQualityWarnings(List.of("missing external rating"));
        return response;
    }

    private List<PortfolioHoldingSummary> createHoldings(int holdingCount) {
        return java.util.stream.IntStream.rangeClosed(1, holdingCount)
                .mapToObj(index -> {
                    PortfolioHoldingSummary holding = new PortfolioHoldingSummary();
                    holding.setProductName("Fund " + index);
                    holding.setProductType("FUND");
                    holding.setProductRiskLevel("R" + (index % 5 + 1));
                    holding.setMarketValue(new BigDecimal(index + "000.00"));
                    holding.setWeight(new BigDecimal(index + ".00"));
                    holding.setFloatingProfitLoss(new BigDecimal(index + "0.00"));
                    holding.setReturnRate(new BigDecimal(index + ".10"));
                    return holding;
                })
                .toList();
    }

    private void assertNoSensitiveFields(String contextJson) {
        String lower = contextJson.toLowerCase(Locale.ROOT);
        assertFalse(lower.contains("customerid"));
        assertFalse(lower.contains("userId".toLowerCase(Locale.ROOT)));
        assertFalse(lower.contains("accountid"));
        assertFalse(lower.contains("phone"));
        assertFalse(lower.contains("email"));
        assertFalse(lower.contains("token"));
        assertFalse(lower.contains("authorization"));
    }

    private boolean responseHasDiagnosis(AiChatResponse response) {
        return response.getDiagnosis() != null;
    }

    private AiContextSummary emptyContextSummary() {
        AiContextSummary summary = new AiContextSummary();
        summary.setHasValidRiskAssessment(false);
        summary.setMessage(AiRiskContextService.NO_VALID_RISK_CONTEXT_MESSAGE);
        return summary;
    }

    private AiContextSummary validContextSummary() {
        AiContextSummary summary = new AiContextSummary();
        summary.setHasValidRiskAssessment(true);
        summary.setRiskLevel("HIGH");
        summary.setRiskLevelLabel("高风险");
        summary.setRiskScore(new BigDecimal("92.000000"));
        summary.setDataAsOf("2026-06-18T20:00:00+08:00");
        summary.setMessage("本次分析依据：高风险 · 92分");
        return summary;
    }

    private AiRiskContext highRiskContext() {
        AiRiskContext context = new AiRiskContext();
        context.setAssessmentId(202L);
        context.setQuestionnaireId("RISK_ASSESSMENT_FORMAL_2026");
        context.setRiskLevel("HIGH");
        context.setRiskLevelLabel("高风险");
        context.setTotalScore(new BigDecimal("92.000000"));
        context.setAssessedAt(LocalDateTime.of(2026, 6, 18, 19, 55, 29));
        context.setValidUntil(LocalDateTime.of(2027, 6, 18, 19, 55, 29));
        context.setStatus("VALID");
        context.setDataAsOf(OffsetDateTime.parse("2026-06-18T20:00:00+08:00"));
        context.setAssessmentUpdatedAt(LocalDateTime.of(2026, 6, 18, 19, 55, 29));
        context.setValid(true);
        return context;
    }
}
