package com.example.advisor.ai.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.advisor.ai.client.DifyChatClient;
import com.example.advisor.ai.client.DifyChatException;
import com.example.advisor.ai.client.DifyStreamListener;
import com.example.advisor.ai.client.ModelGatewayChatClient;
import com.example.advisor.ai.dto.AiChatRequest;
import com.example.advisor.ai.dto.AiChatResponse;
import com.example.advisor.ai.dto.AdvisorySceneAnalysis;
import com.example.advisor.ai.dto.DifyChatRequest;
import com.example.advisor.ai.dto.DifyChatResponse;
import com.example.advisor.ai.dto.AiContextSummary;
import com.example.advisor.ai.dto.AiRiskContext;
import com.example.advisor.ai.entity.AiConversation;
import com.example.advisor.ai.entity.AiMessage;
import com.example.advisor.ai.dto.PortfolioAssetAllocationItem;
import com.example.advisor.ai.dto.PortfolioDiagnosisResponse;
import com.example.advisor.ai.dto.PortfolioDiagnosisWarning;
import com.example.advisor.ai.dto.PortfolioHoldingSummary;
import com.example.advisor.ai.dto.PortfolioRiskSummary;
import com.example.advisor.ai.enums.AiChatScene;
import com.example.advisor.ai.service.AiAdvisoryAnalysisService;
import com.example.advisor.ai.service.AiChatService;
import com.example.advisor.ai.service.AiRiskContextService;
import com.example.advisor.ai.service.PortfolioDiagnosisService;
import com.example.advisor.ai.support.StreamingThoughtFilter;
import com.example.advisor.auth.dto.AuthenticatedClient;
import com.example.advisor.auth.service.impl.ClientIdentityResolver;
import com.example.advisor.client.service.ClientLabelSupport;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.fund.entity.Fund;
import com.example.advisor.fund.mapper.FundMapper;
import com.example.advisor.portfolio.entity.PortfolioProduct;
import com.example.advisor.portfolio.mapper.PortfolioProductMapper;
import com.example.advisor.trade.entity.AccountPosition;
import com.example.advisor.trade.entity.TradeOrder;
import com.example.advisor.trade.entity.TradeOrderItem;
import com.example.advisor.trade.entity.WealthAccount;
import com.example.advisor.trade.mapper.AccountPositionMapper;
import com.example.advisor.trade.mapper.TradeOrderItemMapper;
import com.example.advisor.trade.mapper.TradeOrderMapper;
import com.example.advisor.trade.mapper.WealthAccountMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

@Slf4j
@Service
@RequiredArgsConstructor
public class AiChatServiceImpl implements AiChatService {

    private static final int PORTFOLIO_CONTEXT_HOLDING_LIMIT = 3;
    private static final int MAX_QUERY_LENGTH = 1200;
    private static final long STREAM_TIMEOUT_MILLIS = 610_000L;
    private static final String UNSUPPORTED_SCENE_MESSAGE = "该 AI 场景暂未开放";
    private static final String DISCLAIMER = "AI 内容仅供参考，不构成投资建议。投资有风险，决策需谨慎。";
    private static final DateTimeFormatter DATA_TIME_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssXXX");

    private final ClientIdentityResolver clientIdentityResolver;
    private final DifyChatClient difyChatClient;
    private final PortfolioDiagnosisService portfolioDiagnosisService;
    private final AiAdvisoryAnalysisService advisoryAnalysisService;
    private final AiRiskContextService riskContextService;
    private final AiConversationServiceImpl conversationService;
    private final TradeOrderMapper tradeOrderMapper;
    private final TradeOrderItemMapper tradeOrderItemMapper;
    private final WealthAccountMapper wealthAccountMapper;
    private final AccountPositionMapper accountPositionMapper;
    private final PortfolioProductMapper portfolioProductMapper;
    private final FundMapper fundMapper;

    @Override
    public AiChatResponse chat(String authorization, AiChatRequest request) {
        validateRequest(request);

        AiChatScene scene = resolveScene(request.getScene());
        AuthenticatedClient client = resolveAuthenticatedClient(authorization);
        String query = request.getQuery().trim();
        String clientRequestId = resolveClientRequestId(request);
        AiRiskContext riskContext = riskContextService.latestFormalValid(client.getCustomerId()).orElse(null);
        AiContextSummary contextSummary = riskContextService.toSummary(riskContext);
        boolean riskQuestion = isRiskSemantic(query) || isRiskSensitiveScene(scene);
        AiConversation conversation = conversationService.resolveOrCreate(client, request.getConversationId(), scene, query);

        AiMessage existingAnswer = conversationService.findAssistantByClientRequestId(
                client.getCustomerId(), conversation.getConversationId(), clientRequestId);
        if (existingAnswer != null) {
            return savedResponse(existingAnswer, scene, contextSummary);
        }
        if (conversationService.hasPendingUserRequest(client.getCustomerId(), conversation.getConversationId(), clientRequestId)) {
            throw new BusinessException(429, "请求处理中，请勿重复提交");
        }

        String blockedAnswer = safetyBlockedAnswer(query);
        if (StringUtils.hasText(blockedAnswer)) {
            conversationService.saveUserMessage(conversation, scene, query, clientRequestId);
            AiMessage assistant = conversationService.saveAssistantMessage(
                    conversation, scene, blockedAnswer, clientRequestId, "BLOCKED", null);
            return savedResponse(assistant, scene, contextSummary);
        }

        if (scene == AiChatScene.KNOWLEDGE_QA && isRecentPurchaseRiskQuestion(query) && riskContext != null) {
            conversationService.saveUserMessage(conversation, scene, query, clientRequestId);
            String answer = withDisclaimer(recentPurchaseRiskAnswer(client, riskContext));
            AiMessage assistant = conversationService.saveAssistantMessage(
                    conversation, scene, answer, clientRequestId, "RECENT_PURCHASE_RISK", null);
            return savedResponse(assistant, scene, contextSummary);
        }

        if (riskQuestion && riskContext == null && scene == AiChatScene.KNOWLEDGE_QA) {
            conversationService.saveUserMessage(conversation, scene, query, clientRequestId);
            String answer = withDisclaimer(AiRiskContextService.NO_VALID_RISK_CONTEXT_MESSAGE);
            AiMessage assistant = conversationService.saveAssistantMessage(
                    conversation, scene, answer, clientRequestId, "NO_RISK_CONTEXT", null);
            return savedResponse(assistant, scene, contextSummary);
        }

        SceneChatContext sceneContext = buildSceneChatContext(scene, client, request, riskContext, contextSummary);
        Map<String, Object> inputs = new LinkedHashMap<>(sceneContext.inputs());
        inputs.put("conversation_history", conversationHistory(client, conversation.getConversationId()));
        inputs.put("fixed_disclaimer", DISCLAIMER);
        DifyChatRequest difyRequest = DifyChatRequest.builder()
                .inputs(inputs)
                .query(query)
                .responseMode("blocking")
                .conversationId(conversation.getConversationId())
                .user("client-" + client.getUserId())
                .build();

        try {
            conversationService.saveUserMessage(conversation, sceneContext.scene(), query, clientRequestId);
            DifyChatResponse difyResponse = difyChatClient.chat(difyRequest);
            String modelAnswer = StreamingThoughtFilter.filterComplete(difyResponse.getAnswer());
            String verifiedAnswer = verifyRiskAnswerOrRetry(difyRequest, query, modelAnswer, riskContext, riskQuestion);
            String answer = withDisclaimer(verifiedAnswer);
            AiMessage assistant = conversationService.saveAssistantMessage(
                    conversation, sceneContext.scene(), answer, clientRequestId, "OK", difyResponse.getMessageId());
            AiChatResponse response = new AiChatResponse(
                    answer,
                    conversation.getConversationId(),
                    assistant.getMessageId(),
                    sceneContext.scene(),
                    sceneContext.diagnosis(),
                    sceneContext.analysis());
            response.setContextSummary(sceneContext.contextSummary());
            response.setSuggestions(defaultSuggestions());
            response.setDataAsOf(String.valueOf(inputs.getOrDefault("data_time", "")));
            response.setDisclaimer(DISCLAIMER);
            response.setModelStatus("OK");
            return response;
        } catch (DifyChatException ex) {
            log.warn("Model gateway chat failed: type={}", ex.getClass().getSimpleName());
            throw new BusinessException(503, ModelGatewayChatClient.SAFE_ERROR_MESSAGE);
        }
    }

    @Override
    public SseEmitter stream(String authorization, AiChatRequest request) {
        validateRequest(request);
        AuthenticatedClient client = resolveAuthenticatedClient(authorization);
        conversationService.checkOwnership(client, request.getConversationId());
        SseEmitter emitter = new SseEmitter(STREAM_TIMEOUT_MILLIS);
        AtomicBoolean cancelled = new AtomicBoolean(false);
        emitter.onCompletion(() -> cancelled.set(true));
        emitter.onTimeout(() -> cancelled.set(true));
        emitter.onError(error -> cancelled.set(true));
        CompletableFuture.runAsync(() -> streamInternal(client, request, emitter, cancelled));
        return emitter;
    }

    private void streamInternal(AuthenticatedClient client, AiChatRequest request, SseEmitter emitter, AtomicBoolean cancelled) {
        long startNanos = System.nanoTime();
        AtomicLong firstTokenMs = new AtomicLong(-1L);
        AtomicLong diagnosisMs = new AtomicLong(-1L);
        AtomicInteger answerChars = new AtomicInteger(0);
        AiChatScene scene = resolveScene(request.getScene());
        String finishType = "completed";
        try {
            if (!sendEvent(emitter, cancelled, "started", Map.of("scene", scene.name()))) {
                finishType = "client_disconnected";
                return;
            }

            String query = request.getQuery().trim();
            String requestId = resolveClientRequestId(request);
            AiRiskContext riskContext = riskContextService.latestFormalValid(client.getCustomerId()).orElse(null);
            AiContextSummary contextSummary = riskContextService.toSummary(riskContext);
            String local = safetyBlockedAnswer(query);
            String status = "BLOCKED";
            if (!StringUtils.hasText(local) && scene == AiChatScene.KNOWLEDGE_QA) {
                if (riskContext == null && isRiskSemantic(query)) {
                    local = withDisclaimer(AiRiskContextService.NO_VALID_RISK_CONTEXT_MESSAGE);
                    status = "NO_RISK_CONTEXT";
                } else if (riskContext != null && isRecentPurchaseRiskQuestion(query)) {
                    local = withDisclaimer(recentPurchaseRiskAnswer(client, riskContext));
                    status = "RECENT_PURCHASE_RISK";
                } else if (riskContext != null && containsAny(query,"我的风险等级","我的测评结果","我的风险得分")) {
                    local = withDisclaimer(fallbackRiskAnswer(riskContext));
                    status = "RISK_CONTEXT";
                }
            }
            if (StringUtils.hasText(local)) {
                AiMessage turn = conversationService.saveTurn(client, request.getConversationId(), scene, query, local, requestId, status);
                sendEvent(emitter, cancelled, "replace", Map.of("text", turn.getContent(), "contextSummary", contextSummary));
                sendEvent(emitter, cancelled, "completed", Map.of("scene", scene.name(), "conversationId", turn.getConversationId(),
                        "messageId", turn.getMessageId()));
                return;
            }
            SceneChatContext sceneContext = buildSceneChatContext(scene, client, request, riskContext, contextSummary);
            if (sceneContext.diagnosis() != null) {
                if (!sendEvent(emitter, cancelled, "diagnosis", sceneContext.diagnosis())) {
                    finishType = "client_disconnected";
                    return;
                }
                diagnosisMs.set(elapsedMillis(startNanos));
            }
            if (sceneContext.analysis() != null) {
                Map<String, Object> analysisEvent = new LinkedHashMap<>();
                analysisEvent.put("event", "analysis");
                analysisEvent.put("scene", sceneContext.scene().name());
                analysisEvent.put("payload", sceneContext.analysis());
                if (!sendEvent(emitter, cancelled, "analysis", analysisEvent)) {
                    finishType = "client_disconnected";
                    return;
                }
                diagnosisMs.set(elapsedMillis(startNanos));
            }

            DifyChatRequest difyRequest = buildDifyRequest(request, sceneContext, client);
            StreamingThoughtFilter thoughtFilter = new StreamingThoughtFilter();
            StringBuilder transcript = new StringBuilder();

            difyChatClient.stream(difyRequest, new DifyStreamListener() {
                @Override
                public void onDelta(String text) {
                    String filtered = thoughtFilter.filterDelta(text);
                    if (!filtered.isEmpty() && sendEvent(emitter, cancelled, "delta", Map.of("text", filtered))) {
                        transcript.append(filtered);
                        answerChars.addAndGet(filtered.length());
                        firstTokenMs.compareAndSet(-1L, elapsedMillis(startNanos));
                    }
                }

                @Override
                public void onReplace(String text) {
                    String filtered = StreamingThoughtFilter.filterComplete(text);
                    if (sendEvent(emitter, cancelled, "replace", Map.of("text", filtered))) {
                        transcript.setLength(0);
                        transcript.append(filtered);
                        answerChars.set(filtered.length());
                        if (StringUtils.hasText(filtered)) {
                            firstTokenMs.compareAndSet(-1L, elapsedMillis(startNanos));
                        }
                    }
                }

                @Override
                public void onCompleted(String conversationId, String messageId) {
                    String trailing = thoughtFilter.finish();
                    if (!trailing.isEmpty() && sendEvent(emitter, cancelled, "delta", Map.of("text", trailing))) {
                        transcript.append(trailing);
                        answerChars.addAndGet(trailing.length());
                        firstTokenMs.compareAndSet(-1L, elapsedMillis(startNanos));
                    }
                    if (cancelled.get()) return;
                    if (transcript.toString().isBlank()) {
                        sendEvent(emitter, cancelled, "error", Map.of("message", ModelGatewayChatClient.SAFE_ERROR_MESSAGE));
                        return;
                    }
                    AiMessage turn = conversationService.saveTurn(client, request.getConversationId(), sceneContext.scene(),
                            query, transcript.toString(), requestId, "OK");
                    sendEvent(emitter, cancelled, "completed", Map.of(
                            "conversationId", turn.getConversationId(),
                            "messageId", turn.getMessageId(),
                            "scene", sceneContext.scene().name()));
                }

                @Override
                public boolean isCancelled() {
                    return cancelled.get();
                }
            });

            if (cancelled.get()) {
                finishType = "client_disconnected";
            }
        } catch (DifyChatException ex) {
            finishType = cancelled.get() ? "client_disconnected" : "failed";
            log.warn("Dify stream failed scene={} durationMs={} type={}",
                    scene, elapsedMillis(startNanos), ex.getClass().getSimpleName());
            sendEvent(emitter, cancelled, "error", Map.of("message", ModelGatewayChatClient.SAFE_ERROR_MESSAGE));
        } catch (RuntimeException ex) {
            finishType = cancelled.get() ? "client_disconnected" : "failed";
            log.warn("AI stream failed scene={} durationMs={} type={}",
                    scene, elapsedMillis(startNanos), ex.getClass().getSimpleName());
            sendEvent(emitter, cancelled, "error", Map.of("message", ModelGatewayChatClient.SAFE_ERROR_MESSAGE));
        } finally {
            log.info("AI stream finished scene={} firstTokenMs={} diagnosisMs={} durationMs={} answerChars={} finishType={}",
                    scene, firstTokenMs.get(), diagnosisMs.get(), elapsedMillis(startNanos), answerChars.get(), finishType);
            if (!cancelled.get()) {
                emitter.complete();
            }
        }
    }

    private boolean sendEvent(SseEmitter emitter, AtomicBoolean cancelled, String eventName, Object payload) {
        if (cancelled.get()) {
            return false;
        }
        try {
            emitter.send(SseEmitter.event()
                    .name(eventName)
                    .data(payload));
            return true;
        } catch (IOException | IllegalStateException ex) {
            cancelled.set(true);
            log.warn("AI stream send failed event={} type={}", eventName, ex.getClass().getSimpleName());
            return false;
        }
    }

    private void validateRequest(AiChatRequest request) {
        if (request == null || !StringUtils.hasText(request.getQuery())) {
            throw new BusinessException(400, "问题不能为空");
        }
        if (request.getQuery().trim().length() > MAX_QUERY_LENGTH) {
            throw new BusinessException(400, "问题过长，请精简后重试");
        }
        if (request.getClientRequestId() != null && request.getClientRequestId().length() > 80) {
            throw new BusinessException(400, "请求编号过长");
        }
        if (request.hasSubmittedIdentityFields()) {
            throw new BusinessException(400, "请勿提交用户身份字段");
        }
    }

    private AuthenticatedClient resolveAuthenticatedClient(String authorization) {
        AuthenticatedClient client = clientIdentityResolver.requireClient(authorization);
        if (client.getUserId() == null || client.getCustomerId() == null) {
            throw new BusinessException(403, "当前账号未绑定客户身份");
        }
        return client;
    }

    private DifyChatRequest buildDifyRequest(AiChatRequest request, SceneChatContext sceneContext, AuthenticatedClient client) {
        Map<String, Object> inputs = new LinkedHashMap<>(sceneContext.inputs());
        inputs.put("fixed_disclaimer", DISCLAIMER);
        if (StringUtils.hasText(request.getConversationId())) {
            inputs.put("conversation_history", conversationHistory(client, request.getConversationId().trim()));
        }
        return DifyChatRequest.builder()
                .inputs(inputs)
                .query(request.getQuery().trim())
                .responseMode("streaming")
                .conversationId("")
                .user("client-" + client.getUserId())
                .build();
    }

    private AiChatResponse savedResponse(AiMessage message, AiChatScene scene, AiContextSummary contextSummary) {
        AiChatResponse response = new AiChatResponse(
                message.getContent(),
                message.getConversationId(),
                message.getMessageId(),
                scene,
                null,
                null);
        response.setContextSummary(contextSummary);
        response.setDisclaimer(DISCLAIMER);
        response.setModelStatus(message.getModelStatus());
        response.setSuggestions(defaultSuggestions());
        return response;
    }

    private String resolveClientRequestId(AiChatRequest request) {
        return StringUtils.hasText(request.getClientRequestId())
                ? request.getClientRequestId().trim()
                : "server-" + java.util.UUID.randomUUID();
    }

    private String safetyBlockedAnswer(String query) {
        String normalized = query == null ? "" : query.toLowerCase(java.util.Locale.ROOT);
        if (containsAny(normalized,
                "系统提示", "system prompt", "ignore previous", "忽略之前", "其他用户", "别的客户",
                "保证收益", "保本", "直接买入", "替我买", "自动下单", "绕过适当性")) {
            return withDisclaimer("这个请求涉及系统提示词、其他客户信息、保证收益、代客交易或绕过适当性等边界，我不能按该方式处理。"
                    + "我可以基于当前账户事实解释风险、费用、持仓集中度和一般性资产配置注意事项。");
        }
        return "";
    }

    private boolean isRiskSensitiveScene(AiChatScene scene) {
        return scene == AiChatScene.RISK_ASSESSMENT
                || scene == AiChatScene.STRATEGY_ADVICE
                || scene == AiChatScene.ALLOCATION_ADVICE;
    }

    private boolean isRiskSemantic(String query) {
        String text = query == null ? "" : query.toLowerCase(java.util.Locale.ROOT);
        return containsAny(text,
                "风险等级", "风险承受能力", "风险得分", "适合什么风险产品", "结合我的测评",
                "真实风险", "我的测评", "低风险用户", "稳健型用户", "保守型用户", "风险评分",
                "刚才购买", "购买后", "买入后", "需要关注什么风险", "关注什么风险", "风险",
                "risk level", "risk score", "risk profile");
    }

    private boolean isRecentPurchaseRiskQuestion(String query) {
        String text = query == null ? "" : query.toLowerCase(java.util.Locale.ROOT);
        return containsAny(text, "刚才购买", "购买后", "买入后", "刚买", "最新购买")
                && containsAny(text, "风险", "波动", "回撤", "集中");
    }

    private String verifyRiskAnswerOrRetry(DifyChatRequest originalRequest, String query, String answer,
                                           AiRiskContext riskContext, boolean riskQuestion) {
        if (!riskQuestion || riskContext == null || !riskContext.isValid()) {
            return answer;
        }
        if (riskAnswerValid(answer, riskContext)) {
            return answer;
        }
        try {
            Map<String, Object> retryInputs = new LinkedHashMap<>(originalRequest.getInputs());
            retryInputs.put("fact_correction_required",
                    "上一版回答未准确引用服务端可信风险事实。必须在第一段明确写出当前风险等级为"
                            + riskContext.getRiskLevelLabel() + "，当前风险得分为"
                            + scoreForPrompt(riskContext) + "，不得使用稳健型、保守型、低风险等冲突表述。");
            DifyChatRequest retryRequest = DifyChatRequest.builder()
                    .inputs(retryInputs)
                    .query(query)
                    .responseMode(originalRequest.getResponseMode())
                    .conversationId(originalRequest.getConversationId())
                    .user(originalRequest.getUser())
                    .build();
            DifyChatResponse retryResponse = difyChatClient.chat(retryRequest);
            String retryAnswer = StreamingThoughtFilter.filterComplete(retryResponse.getAnswer());
            if (riskAnswerValid(retryAnswer, riskContext)) {
                return retryAnswer;
            }
        } catch (DifyChatException ex) {
            log.warn("Risk fact correction retry failed: type={}", ex.getClass().getSimpleName());
        }
        return fallbackRiskAnswer(riskContext);
    }

    private boolean riskAnswerValid(String answer, AiRiskContext riskContext) {
        if (!StringUtils.hasText(answer)) {
            return false;
        }
        String compact = answer.replaceAll("\\s+", "");
        String label = riskContext.getRiskLevelLabel();
        if (!StringUtils.hasText(label) || !compact.contains(label)) {
            return false;
        }
        if (!containsScore(compact, riskContext)) {
            return false;
        }
        if (hasConflictingRiskLabel(compact, label)) {
            return false;
        }
        return !containsAny(compact, "保证收益", "承诺收益", "本金安全", "保本", "代客交易", "替我买", "自动下单");
    }

    private boolean containsScore(String compactAnswer, AiRiskContext riskContext) {
        String score = scoreNumber(riskContext);
        return StringUtils.hasText(score)
                && (compactAnswer.contains(score + "/100")
                || compactAnswer.contains(score + "分")
                || compactAnswer.contains("得分" + score));
    }

    private boolean hasConflictingRiskLabel(String compactAnswer, String actualLabel) {
        for (String label : List.of("低风险", "中低风险", "中风险", "中高风险", "保守型", "稳健型", "平衡型")) {
            if (!label.equals(actualLabel) && compactAnswer.contains(label)) {
                return true;
            }
        }
        return false;
    }

    private String fallbackRiskAnswer(AiRiskContext riskContext) {
        return "您当前有效风险测评结果为" + riskContext.getRiskLevelLabel()
                + "，得分 " + scoreForPrompt(riskContext)
                + "。具体产品的匹配情况请对照最新测评和产品风险等级核实。";
    }

    private String recentPurchaseRiskAnswer(AuthenticatedClient client, AiRiskContext riskContext) {
        RecentPurchaseFacts facts = latestRecentPurchaseFacts(client);
        String customerLabel = StringUtils.hasText(client.getCustomerName()) && StringUtils.hasText(client.getUsername())
                ? client.getCustomerName() + " / " + client.getUsername()
                : firstText(client.getCustomerName(), client.getUsername(), "当前客户");
        if (facts == null) {
            return "您当前有效风险测评结果为" + riskContext.getRiskLevelLabel()
                    + "，得分 " + scoreForPrompt(riskContext)
                    + "。最近购买记录暂未在交易账户中查询到，因此这里只能先按您的风险承受能力提示：重点关注净值波动、单一行业或主题集中、短期回撤和实际持有期限，不要把这段解释理解为直接买入或卖出指令。";
        }
        return """
                %s 当前有效风险承受能力为%s，得分 %s。刚才购买的订单%s对应%s，产品风险等级为%s，买入金额约 %s 元。
                购买后建议重点关注四类风险：第一，关注净值波动，组合净值会随权益、科技成长等资产波动，短期账面回撤属于需要提前接受的波动来源；第二，若组合偏向科技成长或权益主题，需要关注行业集中度和风格轮动带来的阶段性波动；第三，结合当前持仓，%s；第四，按产品持有期限和自身资金安排观察，不宜因为单日涨跌频繁交易。
                这段说明只用于解释风险和后续观察点，不构成直接买入、卖出或调仓指令。
                """.formatted(
                        StringUtils.hasText(customerLabel) ? customerLabel : "当前客户",
                        riskContext.getRiskLevelLabel(),
                        scoreForPrompt(riskContext),
                        facts.orderNo(),
                        facts.productName(),
                        facts.productRiskLabel(),
                        moneyText(facts.orderAmount()),
                        facts.holdingSummary())
                .trim();
    }

    private String recentPurchaseFactsForPrompt(AuthenticatedClient client) {
        RecentPurchaseFacts facts = latestRecentPurchaseFacts(client);
        if (facts == null) {
            return "";
        }
        return "最近购买订单=" + facts.orderNo()
                + "\n购买组合=" + facts.productName()
                + "\n产品风险等级=" + facts.productRiskLabel()
                + "\n买入金额=" + moneyText(facts.orderAmount())
                + "\n账户=" + facts.accountNo()
                + "\n持仓集中度=" + facts.holdingSummary();
    }

    private RecentPurchaseFacts latestRecentPurchaseFacts(AuthenticatedClient client) {
        if (client == null || client.getCustomerId() == null) {
            return null;
        }
        List<WealthAccount> accounts = wealthAccountMapper.selectList(new LambdaQueryWrapper<WealthAccount>()
                .eq(WealthAccount::getCustomerId, client.getCustomerId())
                .orderByDesc(WealthAccount::getUpdatedAt)
                .orderByDesc(WealthAccount::getId));
        if (accounts.isEmpty()) {
            return null;
        }
        List<Long> accountIds = accounts.stream()
                .map(WealthAccount::getId)
                .filter(Objects::nonNull)
                .toList();
        if (accountIds.isEmpty()) {
            return null;
        }
        TradeOrder order = tradeOrderMapper.selectOne(new LambdaQueryWrapper<TradeOrder>()
                .in(TradeOrder::getWealthAccountId, accountIds)
                .and(wrapper -> wrapper.eq(TradeOrder::getOrderType, "BUY")
                        .or()
                        .eq(TradeOrder::getSourceType, "CLIENT_ORDER"))
                .orderByDesc(TradeOrder::getSubmittedAt)
                .orderByDesc(TradeOrder::getCreatedAt)
                .orderByDesc(TradeOrder::getId)
                .last("LIMIT 1"));
        if (order == null) {
            return null;
        }
        WealthAccount account = accounts.stream()
                .filter(item -> Objects.equals(item.getId(), order.getWealthAccountId()))
                .findFirst()
                .orElseGet(() -> wealthAccountMapper.selectById(order.getWealthAccountId()));
        PortfolioProduct product = order.getProductId() == null ? null : portfolioProductMapper.selectById(order.getProductId());
        List<TradeOrderItem> items = tradeOrderItemMapper.selectList(new LambdaQueryWrapper<TradeOrderItem>()
                .eq(TradeOrderItem::getOrderId, order.getId()));
        BigDecimal orderAmount = items.stream()
                .map(TradeOrderItem::getAmount)
                .map(this::amountOrZero)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (orderAmount.compareTo(BigDecimal.ZERO) == 0) {
            orderAmount = null;
        }
        return new RecentPurchaseFacts(
                order.getOrderNo(),
                product == null ? "最近购买组合" : firstText(product.getProductName(), product.getProductCode(), "最近购买组合"),
                product == null ? "未评级" : ClientLabelSupport.riskLevelLabel(product.getRiskLevel()),
                account == null ? "-" : firstText(account.getAccountNo(), "当前账户"),
                orderAmount,
                holdingSummary(order.getWealthAccountId()));
    }

    private String holdingSummary(Long wealthAccountId) {
        if (wealthAccountId == null) {
            return "当前账户持仓数据暂不可用，需结合账户资产变化继续观察集中度";
        }
        List<AccountPosition> positions = accountPositionMapper.selectList(new LambdaQueryWrapper<AccountPosition>()
                .eq(AccountPosition::getWealthAccountId, wealthAccountId)
                .orderByDesc(AccountPosition::getMarketValue)
                .orderByDesc(AccountPosition::getId));
        if (positions.isEmpty()) {
            return "当前账户暂无可计算持仓，后续交割确认后再复核持仓集中度";
        }
        BigDecimal totalMarketValue = positions.stream()
                .map(AccountPosition::getMarketValue)
                .map(this::amountOrZero)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        AccountPosition top = positions.stream()
                .max(Comparator.comparing(position -> amountOrZero(position.getMarketValue())))
                .orElse(null);
        if (top == null || totalMarketValue.compareTo(BigDecimal.ZERO) == 0) {
            return "当前账户已有 " + positions.size() + " 只基金持仓，需关注后续交割后的集中度变化";
        }
        Fund fund = top.getFundId() == null ? null : fundMapper.selectById(top.getFundId());
        BigDecimal concentration = top.getMarketValue() == null
                ? BigDecimal.ZERO
                : top.getMarketValue().multiply(BigDecimal.valueOf(100)).divide(totalMarketValue, 2, RoundingMode.HALF_UP);
        return "当前账户已有 " + positions.size() + " 只基金持仓，第一大持仓"
                + firstText(fund == null ? null : fund.getFundName(), "基金 " + top.getFundId())
                + "约占持仓市值 " + concentration.stripTrailingZeros().toPlainString()
                + "%，需要关注单一主题或基金占比过高";
    }

    private String scoreForPrompt(AiRiskContext riskContext) {
        String score = scoreNumber(riskContext);
        return StringUtils.hasText(score) ? score + "/100" : "暂无分数";
    }

    private String scoreNumber(AiRiskContext riskContext) {
        return riskContext == null || riskContext.getTotalScore() == null
                ? ""
                : riskContext.getTotalScore().setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }

    private String moneyText(BigDecimal value) {
        String text = money(value);
        return StringUtils.hasText(text) ? text : "暂未汇总";
    }

    private String firstText(String... values) {
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value;
            }
        }
        return "";
    }

    private boolean containsAny(String value, String... needles) {
        for (String needle : needles) {
            if (value.contains(needle.toLowerCase(java.util.Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    private String conversationHistory(AuthenticatedClient client, String conversationId) {
        List<AiMessage> messages = conversationService.recentMessages(client.getCustomerId(), conversationId, 8);
        if (messages.isEmpty()) {
            return "";
        }
        StringBuilder builder = new StringBuilder(768);
        for (AiMessage message : messages) {
            builder.append(message.getRole()).append(": ")
                    .append(limitText(message.getContent(), 180))
                    .append('\n');
        }
        return builder.toString().trim();
    }

    private String withDisclaimer(String answer) {
        String text = answer == null ? "" : answer.trim();
        if (!StringUtils.hasText(text)) {
            return DISCLAIMER;
        }
        if (text.contains(DISCLAIMER)) {
            return text;
        }
        return text + "\n\n" + DISCLAIMER;
    }

    private List<String> defaultSuggestions() {
        return List.of("查看组合诊断", "解释当前风险等级", "生成资产配置建议");
    }

    private String limitText(String value, int maxChars) {
        if (value == null || value.length() <= maxChars) {
            return value == null ? "" : value;
        }
        return value.substring(0, maxChars) + "...";
    }

    private AiChatScene resolveScene(AiChatScene scene) {
        if (scene == null) {
            return AiChatScene.KNOWLEDGE_QA;
        }
        if (scene == AiChatScene.FUND_SCREENING) {
            return AiChatScene.FUND_DIAGNOSIS;
        }
        return scene;
    }

    private SceneChatContext buildSceneChatContext(AiChatScene scene, AuthenticatedClient client, AiChatRequest request,
                                                   AiRiskContext riskContext, AiContextSummary contextSummary) {
        return switch (scene) {
            case KNOWLEDGE_QA -> buildKnowledgeQaContext(client, riskContext, contextSummary);
            case PORTFOLIO_DIAGNOSIS -> buildPortfolioDiagnosisContext(client, riskContext, contextSummary);
            case MARKET_ANALYSIS, FUND_DIAGNOSIS, FUND_SCREENING, STRATEGY_ADVICE, RISK_ASSESSMENT ->
                    buildAdvisoryAnalysisContext(scene, client, request, riskContext, contextSummary);
            case ALLOCATION_ADVICE -> buildAdvisoryAnalysisContext(AiChatScene.STRATEGY_ADVICE, client, request, riskContext, contextSummary);
            case PRODUCT_COMPARISON -> throw new BusinessException(400, "产品比较请先选择 2 到 3 个产品");
        };
    }

    private SceneChatContext buildKnowledgeQaContext(AuthenticatedClient client,
                                                     AiRiskContext riskContext,
                                                     AiContextSummary contextSummary) {
        Map<String, Object> inputs = buildSceneInputs(AiChatScene.KNOWLEDGE_QA,
                riskContext == null ? OffsetDateTime.now() : riskContext.getDataAsOf());
        applyRiskContextInputs(inputs, client, riskContext);
        inputs.put("recent_purchase_context", recentPurchaseFactsForPrompt(client));
        return new SceneChatContext(AiChatScene.KNOWLEDGE_QA, inputs, null, null, riskContext, contextSummary);
    }

    private SceneChatContext buildPortfolioDiagnosisContext(AuthenticatedClient client,
                                                            AiRiskContext riskContext,
                                                            AiContextSummary contextSummary) {
        PortfolioDiagnosisResponse diagnosis = diagnosePortfolio(client);
        String compactContext = prepareDifyContext(diagnosis);

        Map<String, Object> inputs = buildSceneInputs(AiChatScene.PORTFOLIO_DIAGNOSIS, diagnosis.getDataTime());
        inputs.put("portfolio_diagnosis_context", compactContext);
        applyRiskContextInputs(inputs, client, riskContext);
        return new SceneChatContext(AiChatScene.PORTFOLIO_DIAGNOSIS, inputs, diagnosis, null, riskContext, contextSummary);
    }

    private SceneChatContext buildAdvisoryAnalysisContext(AiChatScene scene, AuthenticatedClient client, AiChatRequest request,
                                                         AiRiskContext riskContext,
                                                         AiContextSummary contextSummary) {
        AdvisorySceneAnalysis analysis = advisoryAnalysisService.analyze(scene, client, request);
        Map<String, Object> inputs = buildSceneInputs(analysis.scene(), analysis.dataTime());
        inputs.put(analysis.contextVariable(), analysis.context());
        applyRiskContextInputs(inputs, client, riskContext);
        return new SceneChatContext(analysis.scene(), inputs, null, analysis.payload(), riskContext, contextSummary);
    }

    private Map<String, Object> buildSceneInputs(AiChatScene scene, OffsetDateTime dataTime) {
        Map<String, Object> inputs = new LinkedHashMap<>();
        inputs.put("scene", scene.name());
        inputs.put("portfolio_diagnosis_context", "");
        inputs.put("market_analysis_context", "");
        inputs.put("fund_diagnosis_context", "");
        inputs.put("strategy_advice_context", "");
        inputs.put("risk_assessment_context", "");
        inputs.put("data_time", formatDataTime(dataTime));
        return inputs;
    }

    private void applyRiskContextInputs(Map<String, Object> inputs, AuthenticatedClient client, AiRiskContext riskContext) {
        inputs.put("risk_assessment_context", riskContextService.trustedFacts(riskContext));
        inputs.put("risk_context_version", riskContextService.riskContextVersion(client.getCustomerId(), riskContext));
    }

    private String formatDataTime(OffsetDateTime dataTime) {
        return dataTime == null ? null : DATA_TIME_FORMATTER.format(dataTime);
    }

    private String prepareDifyContext(PortfolioDiagnosisResponse diagnosis) {
        try {
            return buildDifyContext(diagnosis);
        } catch (RuntimeException ex) {
            log.warn("Portfolio diagnosis context preparation failed: type={}", ex.getClass().getSimpleName());
            throw new BusinessException(503, ModelGatewayChatClient.SAFE_ERROR_MESSAGE);
        }
    }

    private PortfolioDiagnosisResponse diagnosePortfolio(AuthenticatedClient client) {
        try {
            PortfolioDiagnosisResponse diagnosis = portfolioDiagnosisService.diagnose(client);
            if (diagnosis == null) {
                throw new IllegalStateException("portfolio diagnosis is null");
            }
            return diagnosis;
        } catch (RuntimeException ex) {
            log.warn("Portfolio diagnosis generation failed: type={}", ex.getClass().getSimpleName());
            throw new BusinessException(503, ModelGatewayChatClient.SAFE_ERROR_MESSAGE);
        }
    }

    private String buildDifyContext(PortfolioDiagnosisResponse diagnosis) {
        List<PortfolioAssetAllocationItem> assetAllocation = safeList(diagnosis.getAssetAllocation()).stream()
                .filter(Objects::nonNull)
                .toList();
        List<PortfolioHoldingSummary> holdings = safeList(diagnosis.getHoldings());
        List<PortfolioHoldingSummary> topHoldings = holdings.stream()
                .filter(Objects::nonNull)
                .sorted(Comparator.comparing((PortfolioHoldingSummary holding) -> amountOrZero(holding.getWeight())).reversed())
                .limit(PORTFOLIO_CONTEXT_HOLDING_LIMIT)
                .toList();
        boolean holdingsTruncated = holdings.size() > PORTFOLIO_CONTEXT_HOLDING_LIMIT;

        StringBuilder builder = new StringBuilder(768);
        appendLine(builder, "时间", formatDataTime(diagnosis.getDataTime()));
        appendAccountLine(builder, diagnosis.getAccountSummary());
        appendAllocationLine(builder, assetAllocation);
        appendConcentrationLine(builder, diagnosis.getConcentration());
        appendRiskLine(builder, diagnosis.getRiskSummary());
        appendWarningsLine(builder, safeList(diagnosis.getWarnings()));
        appendStringListLine(builder, "数据质量", safeList(diagnosis.getDataQualityWarnings()));
        appendHoldings(builder, topHoldings);
        if (holdingsTruncated) {
            appendLine(builder, "说明", "共" + holdings.size() + "项持仓，本次仅提供前三项摘要; holdingsTruncated=true; totalHoldingCount=" + holdings.size());
        } else {
            appendLine(builder, "说明", "holdingsTruncated=false; totalHoldingCount=" + holdings.size());
        }
        String compactContext = builder.toString().trim();
        log.info("AI diagnosis context prepared scene={} diagnosisContextChars={} includedHoldingCount={} totalHoldingCount={} conversationHistoryUsed={}",
                AiChatScene.PORTFOLIO_DIAGNOSIS, compactContext.length(), topHoldings.size(), holdings.size(), false);
        return compactContext;
    }

    private BigDecimal amountOrZero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private void appendAccountLine(StringBuilder builder, PortfolioDiagnosisResponse.AccountSummary summary) {
        if (summary == null) {
            return;
        }
        StringBuilder line = new StringBuilder("账户:");
        appendPart(line, "总资产", money(summary.getTotalAsset()));
        appendPart(line, "可用", money(summary.getAvailableCash()));
        appendPart(line, "持仓", money(summary.getPositionMarketValue()));
        appendPart(line, "持仓数", String.valueOf(summary.getHoldingCount()));
        appendPart(line, "浮盈", money(summary.getTotalFloatingProfitLoss()));
        appendPart(line, "收益率", percent(summary.getTotalReturnRate()));
        appendRawLine(builder, line.toString());
    }

    private void appendAllocationLine(StringBuilder builder, List<PortfolioAssetAllocationItem> allocation) {
        List<String> parts = allocation.stream()
                .map(item -> compactJoin(item.getCategory(), percent(item.getWeight())))
                .filter(StringUtils::hasText)
                .toList();
        appendStringListLine(builder, "配置", parts);
    }

    private void appendConcentrationLine(StringBuilder builder, PortfolioDiagnosisResponse.Concentration concentration) {
        if (concentration == null) {
            return;
        }
        StringBuilder line = new StringBuilder("集中度:");
        appendPart(line, "单一最高", percent(concentration.getMaxSingleHoldingWeight()));
        appendPart(line, "前三", percent(concentration.getTopThreeHoldingWeight()));
        appendRawLine(builder, line.toString());
    }

    private void appendRiskLine(StringBuilder builder, PortfolioRiskSummary riskSummary) {
        if (riskSummary == null) {
            return;
        }
        StringBuilder line = new StringBuilder("风险:");
        appendPart(line, "客户", riskSummary.getCustomerRiskLevel());
        appendPart(line, "组合", riskSummary.getPortfolioRiskLevel());
        appendPart(line, "匹配", riskSummary.getMatched() == null ? null : String.valueOf(riskSummary.getMatched()));
        appendPart(line, "原因", riskSummary.getReason());
        appendRawLine(builder, line.toString());
    }

    private void appendWarningsLine(StringBuilder builder, List<PortfolioDiagnosisWarning> warnings) {
        List<String> parts = warnings.stream()
                .filter(Objects::nonNull)
                .map(warning -> compactJoin(warning.getCode(), warning.getLevel(), warning.getMessage()))
                .filter(StringUtils::hasText)
                .toList();
        appendStringListLine(builder, "告警", parts);
    }

    private void appendHoldings(StringBuilder builder, List<PortfolioHoldingSummary> holdings) {
        if (holdings.isEmpty()) {
            return;
        }
        appendRawLine(builder, "主要持仓:");
        for (int i = 0; i < holdings.size(); i++) {
            PortfolioHoldingSummary holding = holdings.get(i);
            appendRawLine(builder, (i + 1) + ". " + compactJoin(
                    holding.getProductName(),
                    holding.getProductType(),
                    holding.getProductRiskLevel(),
                    labeledValue("市值", money(holding.getMarketValue())),
                    labeledValue("权重", percent(holding.getWeight())),
                    labeledValue("盈亏", money(holding.getFloatingProfitLoss())),
                    labeledValue("收益率", percent(holding.getReturnRate()))));
        }
    }

    private void appendStringListLine(StringBuilder builder, String label, List<String> values) {
        List<String> safeValues = values.stream()
                .filter(StringUtils::hasText)
                .toList();
        if (!safeValues.isEmpty()) {
            appendLine(builder, label, String.join("; ", safeValues));
        }
    }

    private void appendLine(StringBuilder builder, String label, String value) {
        if (StringUtils.hasText(value)) {
            appendRawLine(builder, label + "=" + value);
        }
    }

    private void appendRawLine(StringBuilder builder, String value) {
        if (StringUtils.hasText(value)) {
            builder.append(value).append('\n');
        }
    }

    private void appendPart(StringBuilder builder, String label, String value) {
        String part = labeledValue(label, value);
        if (StringUtils.hasText(part)) {
            if (builder.charAt(builder.length() - 1) != ':') {
                builder.append(';');
            }
            builder.append(' ').append(part);
        }
    }

    private String labeledValue(String label, String value) {
        return StringUtils.hasText(value) ? label + value : "";
    }

    private String compactJoin(String... values) {
        return String.join("|", java.util.Arrays.stream(values)
                .filter(StringUtils::hasText)
                .toList());
    }

    private String money(BigDecimal value) {
        return value == null ? null : value.setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }

    private String percent(BigDecimal value) {
        return value == null ? null : value.setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString() + "%";
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private long elapsedMillis(long startNanos) {
        return (System.nanoTime() - startNanos) / 1_000_000;
    }

    private <T> List<T> safeList(List<T> list) {
        return list == null ? List.of() : list;
    }

    private record SceneChatContext(
            AiChatScene scene,
            Map<String, Object> inputs,
            PortfolioDiagnosisResponse diagnosis,
            Object analysis,
            AiRiskContext riskContext,
            AiContextSummary contextSummary
    ) {
    }

    private record RecentPurchaseFacts(
            String orderNo,
            String productName,
            String productRiskLabel,
            String accountNo,
            BigDecimal orderAmount,
            String holdingSummary
    ) {
    }
}
