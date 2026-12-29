package com.example.advisor.ai.controller;

import com.example.advisor.ai.client.DifyChatClient;
import com.example.advisor.ai.client.DifyChatException;
import com.example.advisor.ai.client.DifyStreamListener;
import com.example.advisor.ai.client.ModelGatewayChatClient;
import com.example.advisor.ai.dto.AdvisorySceneAnalysis;
import com.example.advisor.ai.dto.DifyChatRequest;
import com.example.advisor.ai.dto.MarketAnalysisResult;
import com.example.advisor.ai.dto.PortfolioDiagnosisResponse;
import com.example.advisor.ai.enums.AiChatScene;
import com.example.advisor.ai.service.AiAdvisoryAnalysisService;
import com.example.advisor.ai.service.AiConversationService;
import com.example.advisor.ai.service.AiRiskContextService;
import com.example.advisor.ai.service.PortfolioDiagnosisService;
import com.example.advisor.ai.service.impl.AiConversationServiceImpl;
import com.example.advisor.ai.service.impl.AiChatServiceImpl;
import com.example.advisor.auth.dto.AuthenticatedClient;
import com.example.advisor.auth.service.impl.ClientIdentityResolver;
import com.example.advisor.fund.mapper.FundMapper;
import com.example.advisor.portfolio.mapper.PortfolioProductMapper;
import com.example.advisor.trade.mapper.AccountPositionMapper;
import com.example.advisor.trade.mapper.TradeOrderItemMapper;
import com.example.advisor.trade.mapper.TradeOrderMapper;
import com.example.advisor.trade.mapper.WealthAccountMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentCaptor.forClass;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class AiChatStreamControllerTest {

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
    private AiConversationService aiConversationService;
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

    private ObjectMapper objectMapper;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        lenient().when(riskContextService.latestFormalValid(any())).thenReturn(Optional.empty());
        lenient().when(riskContextService.toSummary(any())).thenReturn(null);
        lenient().when(riskContextService.trustedFacts(any())).thenReturn("no risk context");
        lenient().when(riskContextService.riskContextVersion(any(), any())).thenReturn("customer=88;risk=none");
        AiChatServiceImpl service =
                new AiChatServiceImpl(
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
        mockMvc = MockMvcBuilders.standaloneSetup(new AiChatController(service, aiConversationService))
                .setMessageConverters(new MappingJackson2HttpMessageConverter(objectMapper))
                .build();
    }

    @Test
    void streamSendsDiagnosisBeforeModelCompletionAndFiltersThoughts() throws Exception {
        AuthenticatedClient client = AuthenticatedClient.builder().userId(7L).customerId(88L).build();
        PortfolioDiagnosisResponse diagnosis = sampleDiagnosis();
        when(clientIdentityResolver.requireClient("Bearer token")).thenReturn(client);
        when(portfolioDiagnosisService.diagnose(client)).thenReturn(diagnosis);
        doAnswer(invocation -> {
            DifyStreamListener listener = invocation.getArgument(1);
            listener.onDelta("<thi");
            listener.onDelta("nk>secret</think>visible ");
            listener.onDelta("answer");
            listener.onReplace("<think>hidden</think>final answer");
            listener.onCompleted("conv-stream", "msg-stream");
            return null;
        }).when(difyChatClient).stream(any(), any());

        String body = performStream(Map.of(
                "query", "diagnose",
                "conversationId", "conv-old",
                "scene", AiChatScene.PORTFOLIO_DIAGNOSIS.name()));

        assertInOrder(body, "event:started", "event:diagnosis", "event:delta", "event:replace", "event:completed");
        assertTrue(body.contains("\"scene\":\"PORTFOLIO_DIAGNOSIS\""));
        assertTrue(body.contains("\"text\":\"visible \""));
        assertTrue(body.contains("\"text\":\"answer\""));
        assertTrue(body.contains("\"text\":\"final answer\""));
        assertTrue(body.contains("\"conversationId\":\"conv-stream\""));
        assertTrue(body.contains("\"messageId\":\"msg-stream\""));
        assertFalse(body.contains("<think>"));
        assertFalse(body.contains("</think>"));
        assertFalse(body.contains("secret"));
        assertFalse(body.contains("hidden"));
        org.mockito.ArgumentCaptor<DifyChatRequest> captor = forClass(DifyChatRequest.class);
        verify(difyChatClient).stream(captor.capture(), any());
        assertEquals("", captor.getValue().getConversationId());
        assertFalse(captor.getValue().isAutoGenerateName());
    }

    @Test
    void knowledgeQaStreamKeepsConversationAndDisablesDifyTitleGeneration() throws Exception {
        when(clientIdentityResolver.requireClient("Bearer token"))
                .thenReturn(AuthenticatedClient.builder().userId(7L).customerId(88L).build());
        doAnswer(invocation -> {
            DifyStreamListener listener = invocation.getArgument(1);
            listener.onDelta("answer");
            listener.onCompleted("conv-existing", "msg-existing");
            return null;
        }).when(difyChatClient).stream(any(), any());

        String body = performStream(Map.of(
                "query", "what is drawdown",
                "conversationId", "conv-existing",
                "scene", AiChatScene.KNOWLEDGE_QA.name()));

        assertInOrder(body, "event:started", "event:delta", "event:completed");
        org.mockito.ArgumentCaptor<DifyChatRequest> captor = forClass(DifyChatRequest.class);
        verify(difyChatClient).stream(captor.capture(), any());
        DifyChatRequest difyRequest = captor.getValue();
        assertEquals("conv-existing", difyRequest.getConversationId());
        assertEquals("streaming", difyRequest.getResponseMode());
        assertEquals("client-7", difyRequest.getUser());
        assertFalse(difyRequest.isAutoGenerateName());
        assertEquals("AI 内容仅供参考，不构成投资建议。投资有风险，决策需谨慎。", difyRequest.getInputs().get("fixed_disclaimer"));
    }

    @Test
    void analysisSceneSendsAnalysisEventAndNoConversationHistory() throws Exception {
        AuthenticatedClient client = AuthenticatedClient.builder().userId(7L).customerId(88L).build();
        when(clientIdentityResolver.requireClient("Bearer token")).thenReturn(client);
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
        doAnswer(invocation -> {
            DifyStreamListener listener = invocation.getArgument(1);
            listener.onDelta("market answer");
            listener.onCompleted("conv-market", "msg-market");
            return null;
        }).when(difyChatClient).stream(any(), any());

        String body = performStream(Map.of(
                "query", "market",
                "conversationId", "conv-old",
                "scene", AiChatScene.MARKET_ANALYSIS.name()));

        assertInOrder(body, "event:started", "event:analysis", "event:delta", "event:completed");
        assertTrue(body.contains("\"scene\":\"MARKET_ANALYSIS\""));
        assertTrue(body.contains("\"status\":\"OK\""));
        org.mockito.ArgumentCaptor<DifyChatRequest> captor = forClass(DifyChatRequest.class);
        verify(difyChatClient).stream(captor.capture(), any());
        DifyChatRequest difyRequest = captor.getValue();
        assertEquals("", difyRequest.getConversationId());
        assertEquals("MARKET_ANALYSIS", difyRequest.getInputs().get("scene"));
        assertEquals("样本=10只基金", difyRequest.getInputs().get("market_analysis_context"));
        assertEquals("", difyRequest.getInputs().get("fund_diagnosis_context"));
        assertFalse(difyRequest.isAutoGenerateName());
    }

    @Test
    void difyFailureBecomesSafeSseError() throws Exception {
        when(clientIdentityResolver.requireClient("Bearer token"))
                .thenReturn(AuthenticatedClient.builder().userId(7L).customerId(88L).build());
        doThrow(new DifyChatException("upstream secret detail"))
                .when(difyChatClient).stream(any(), any());

        String body = performStream(Map.of(
                "query", "risk question",
                "scene", AiChatScene.KNOWLEDGE_QA.name()));

        assertInOrder(body, "event:started", "event:error");
        assertTrue(body.contains(ModelGatewayChatClient.SAFE_ERROR_MESSAGE));
        assertFalse(body.contains("upstream secret detail"));
    }

    private String performStream(Map<String, String> request) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/client/ai/chat/stream")
                        .header("Authorization", "Bearer token")
                        .accept(MediaType.TEXT_EVENT_STREAM)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(request().asyncStarted())
                .andReturn();
        result.getAsyncResult(5_000);
        return mockMvc.perform(asyncDispatch(result))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, MediaType.TEXT_EVENT_STREAM_VALUE + ";charset=UTF-8"))
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
    }

    private PortfolioDiagnosisResponse sampleDiagnosis() {
        PortfolioDiagnosisResponse response = new PortfolioDiagnosisResponse();
        response.setDataTime(OffsetDateTime.parse("2026-06-15T10:30:00+08:00"));
        response.getAccountSummary().setTotalAsset(new BigDecimal("100000.00"));
        response.getAccountSummary().setPositionMarketValue(new BigDecimal("90000.00"));
        response.getAccountSummary().setHoldingCount(1);
        return response;
    }

    private void assertInOrder(String value, String... fragments) {
        int previous = -1;
        for (String fragment : fragments) {
            int current = value.indexOf(fragment);
            assertTrue(current > previous, "Expected " + fragment + " after index " + previous + " in:\n" + value);
            previous = current;
        }
    }
}
