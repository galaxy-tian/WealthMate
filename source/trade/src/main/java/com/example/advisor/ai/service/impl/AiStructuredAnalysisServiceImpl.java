package com.example.advisor.ai.service.impl;

import com.example.advisor.ai.client.DifyChatClient;
import com.example.advisor.ai.client.DifyChatException;
import com.example.advisor.ai.client.ModelGatewayChatClient;
import com.example.advisor.ai.dto.AdvisorySceneAnalysis;
import com.example.advisor.ai.dto.AiAnalysisResponse;
import com.example.advisor.ai.dto.AiChatRequest;
import com.example.advisor.ai.dto.AiContextSummary;
import com.example.advisor.ai.dto.AiProductComparisonRequest;
import com.example.advisor.ai.dto.AiRiskContext;
import com.example.advisor.ai.dto.DifyChatRequest;
import com.example.advisor.ai.dto.DifyChatResponse;
import com.example.advisor.ai.dto.PortfolioAssetAllocationItem;
import com.example.advisor.ai.dto.PortfolioDiagnosisResponse;
import com.example.advisor.ai.dto.PortfolioDiagnosisWarning;
import com.example.advisor.ai.dto.PortfolioHoldingSummary;
import com.example.advisor.ai.dto.RiskAssessmentResult;
import com.example.advisor.ai.dto.StrategyAdviceResult;
import com.example.advisor.ai.enums.AiChatScene;
import com.example.advisor.ai.service.AiAdvisoryAnalysisService;
import com.example.advisor.ai.service.AiRiskContextService;
import com.example.advisor.ai.service.AiStructuredAnalysisService;
import com.example.advisor.ai.service.PortfolioDiagnosisService;
import com.example.advisor.auth.dto.AuthenticatedClient;
import com.example.advisor.auth.service.impl.ClientIdentityResolver;
import com.example.advisor.client.service.ClientLabelSupport;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.portfolio.dto.PortfolioHoldingResponse;
import com.example.advisor.portfolio.dto.PortfolioProductAssetAllocationResponse;
import com.example.advisor.portfolio.dto.PortfolioProductDetailResponse;
import com.example.advisor.portfolio.dto.PortfolioProductRiskMetricResponse;
import com.example.advisor.portfolio.service.PortfolioProductService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@Slf4j
@Service
@RequiredArgsConstructor
public class AiStructuredAnalysisServiceImpl implements AiStructuredAnalysisService {

    private static final String DISCLAIMER =
            "AI 内容仅供参考，不构成投资建议。投资有风险，决策需谨慎。";
    private static final String JSON_SCHEMA = """
            只返回 JSON 对象，不要 Markdown 代码块。允许字段：
            summary:string,
            strengths:string[],
            risks:string[],
            concentrationIssues:string[],
            allocationObservations:string[],
            actionSuggestions:string[],
            commonPoints:string[],
            differences:string[],
            riskComparison:string[],
            costComparison:string[],
            suitableFor:string[],
            cautions:string[],
            riskLevel:string
            """;
    private static final long PORTFOLIO_DIAGNOSIS_CACHE_TTL_MS = Duration.ofMinutes(10).toMillis();

    private final ClientIdentityResolver clientIdentityResolver;
    private final PortfolioDiagnosisService portfolioDiagnosisService;
    private final AiAdvisoryAnalysisService advisoryAnalysisService;
    private final AiRiskContextService riskContextService;
    private final PortfolioProductService portfolioProductService;
    private final DifyChatClient modelClient;
    private final ObjectMapper objectMapper;
    private final ConcurrentMap<StructuredRequestKey, CachedStructuredAnalysis> portfolioDiagnosisCache = new ConcurrentHashMap<>();

    @Override
    public AiAnalysisResponse portfolioDiagnosis(String authorization, String clientRequestId) {
        AuthenticatedClient client = requireClient(authorization);
        String normalizedClientRequestId = normalizeClientRequestId(clientRequestId);
        if (StringUtils.hasText(normalizedClientRequestId)) {
            return portfolioDiagnosisWithCache(client, normalizedClientRequestId);
        }
        return generatePortfolioDiagnosis(client, normalizedClientRequestId);
    }

    private AiAnalysisResponse portfolioDiagnosisWithCache(AuthenticatedClient client, String clientRequestId) {
        cleanupPortfolioDiagnosisCache();
        StructuredRequestKey key = new StructuredRequestKey(
                client.getCustomerId(), AiChatScene.PORTFOLIO_DIAGNOSIS.name(), clientRequestId);
        CachedStructuredAnalysis created = new CachedStructuredAnalysis(new CompletableFuture<>(), System.currentTimeMillis());
        CachedStructuredAnalysis existing = portfolioDiagnosisCache.putIfAbsent(key, created);
        if (existing != null) {
            log.info("portfolio diagnosis reuse: customerId={}, clientRequestId={}, completed={}",
                    maskCustomerId(client.getCustomerId()), clientRequestId, existing.future().isDone());
            return copyAnalysis(awaitCached(existing.future(), key));
        }
        try {
            AiAnalysisResponse response = generatePortfolioDiagnosis(client, clientRequestId);
            created.future().complete(response);
            return copyAnalysis(response);
        } catch (RuntimeException ex) {
            created.future().completeExceptionally(ex);
            portfolioDiagnosisCache.remove(key, created);
            throw ex;
        }
    }

    private AiAnalysisResponse generatePortfolioDiagnosis(AuthenticatedClient client, String clientRequestId) {
        long startedNanos = System.nanoTime();
        PortfolioDiagnosisResponse diagnosis = portfolioDiagnosisService.diagnose(client);
        AiContextSummary contextSummary = currentContextSummary(client);
        String dataAsOf = formatDataTime(diagnosis.getDataTime());
        String context = serializeFacts(diagnosis);
        AiAnalysisResponse fallback = fallbackPortfolioDiagnosis(diagnosis, dataAsOf);
        log.info("portfolio diagnosis started: customerId={}, clientRequestId={}, holdings={}",
                maskCustomerId(client.getCustomerId()), safeLogValue(clientRequestId), diagnosis.getHoldings().size());
        AiAnalysisResponse response = generateStructured(
                AiChatScene.PORTFOLIO_DIAGNOSIS,
                "当前账户组合诊断",
                "请基于服务端组合事实，生成结构化组合诊断。不得生成交易订单或一键购买建议。",
                context,
                dataAsOf,
                fallback,
                contextSummary,
                clientRequestId);
        log.info("portfolio diagnosis generated: costMs={}, holdings={}, warnings={}",
                elapsedMillis(startedNanos), diagnosis.getHoldings().size(), diagnosis.getWarnings().size());
        return response;
    }

    @Override
    public AiAnalysisResponse riskExplanation(String authorization, String clientRequestId) {
        AuthenticatedClient client = requireClient(authorization);
        AdvisorySceneAnalysis analysis = advisoryAnalysisService.analyze(AiChatScene.RISK_ASSESSMENT, client, new AiChatRequest());
        RiskAssessmentResult result = (RiskAssessmentResult) analysis.payload();
        AiContextSummary contextSummary = currentContextSummary(client);
        String dataAsOf = formatDataTime(result.getDataTime());
        AiAnalysisResponse fallback = fallbackRisk(result, dataAsOf);
        return generateStructured(
                AiChatScene.RISK_ASSESSMENT,
                "当前风险等级解释",
                "请解释正式风险测评结果的含义、边界和需要关注的风险。不得修改风险等级或作为交易放行依据。",
                analysis.context(),
                dataAsOf,
                fallback,
                contextSummary,
                clientRequestId);
    }

    @Override
    public AiAnalysisResponse allocationAdvice(String authorization, String clientRequestId) {
        AuthenticatedClient client = requireClient(authorization);
        AdvisorySceneAnalysis analysis = advisoryAnalysisService.analyze(AiChatScene.STRATEGY_ADVICE, client, new AiChatRequest());
        StrategyAdviceResult result = (StrategyAdviceResult) analysis.payload();
        AiContextSummary contextSummary = currentContextSummary(client);
        String dataAsOf = formatDataTime(result.getDataTime());
        AiAnalysisResponse fallback = fallbackAllocation(result, dataAsOf);
        return generateStructured(
                AiChatScene.ALLOCATION_ADVICE,
                "资产配置建议",
                "请基于当前风险等级和资产配置事实，生成一般性资产配置观察。不得创建调仓计划或交易金额。",
                analysis.context(),
                dataAsOf,
                fallback,
                contextSummary,
                clientRequestId);
    }

    @Override
    public AiAnalysisResponse productComparison(String authorization, AiProductComparisonRequest request) {
        requireClient(authorization);
        List<Long> productIds = normalizeProductIds(request == null ? null : request.getProductIds());
        List<PortfolioProductDetailResponse> products = productIds.stream()
                .map(this::requireListedProduct)
                .toList();
        String dataAsOf = OffsetDateTime.now().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);
        String context = productComparisonContext(products);
        AiAnalysisResponse fallback = fallbackProductComparison(products, dataAsOf);
        return generateStructured(
                AiChatScene.PRODUCT_COMPARISON,
                "投顾产品比较",
                "请只基于服务端提供的已上架产品事实进行比较，不得编造收益、排名或实时行情。"
                        + "回答中只能使用中文风险等级，不得输出 LOW、MEDIUM_LOW、MEDIUM、MEDIUM_HIGH、HIGH 等枚举代码。",
                context,
                dataAsOf,
                fallback,
                null,
                request == null ? null : request.getClientRequestId());
    }

    private AiAnalysisResponse generateStructured(AiChatScene scene, String title, String query,
                                                  String context, String dataAsOf,
                                                  AiAnalysisResponse fallback,
                                                  AiContextSummary contextSummary,
                                                  String clientRequestId) {
        Map<String, Object> inputs = new LinkedHashMap<>();
        inputs.put("scene", scene.name());
        inputs.put("data_time", dataAsOf);
        inputs.put("structured_context", context);
        inputs.put("output_schema", JSON_SCHEMA);
        DifyChatRequest request = DifyChatRequest.builder()
                .inputs(inputs)
                .query(query)
                .conversationId("")
                .responseMode("blocking")
                .user("client-ai-structured")
                .build();
        try {
            long modelStartedNanos = System.nanoTime();
            DifyChatResponse modelResponse = modelClient.chat(request);
            log.info("model gateway costMs={} scene={} requestIdPresent={}",
                    elapsedMillis(modelStartedNanos), scene, StringUtils.hasText(clientRequestId));
            long parseStartedNanos = System.nanoTime();
            AiAnalysisResponse response = parse(modelResponse.getAnswer(), fallback);
            log.info("parse costMs={} scene={} requestIdPresent={}",
                    elapsedMillis(parseStartedNanos), scene, StringUtils.hasText(clientRequestId));
            response.setTitle(title);
            response.setDataAsOf(dataAsOf);
            response.setDisclaimer(DISCLAIMER);
            if (!StringUtils.hasText(response.getModelStatus()) || "FALLBACK".equals(response.getModelStatus())) {
                response.setModelStatus("OK");
            }
            response.setConversationId("structured-" + UUID.randomUUID().toString().replace("-", ""));
            response.setMessageId(modelResponse.getMessageId());
            response.setContextSummary(contextSummary);
            return response;
        } catch (DifyChatException ex) {
            log.warn("Structured AI generation unavailable scene={} requestIdPresent={}",
                    scene, StringUtils.hasText(clientRequestId));
            fallback.setModelStatus(isTimeout(ex) ? "TIMEOUT" : "UNAVAILABLE");
            fallback.setDisclaimer(DISCLAIMER);
            fallback.setContextSummary(contextSummary);
            return fallback;
        } catch (RuntimeException ex) {
            log.warn("Structured AI parsing failed scene={} type={}", scene, ex.getClass().getSimpleName());
            fallback.setModelStatus("FORMAT_ERROR");
            fallback.setDisclaimer(DISCLAIMER);
            fallback.setContextSummary(contextSummary);
            return fallback;
        }
    }

    private AiAnalysisResponse parse(String answer, AiAnalysisResponse fallback) {
        String json = extractJson(answer);
        if (!StringUtils.hasText(json)) {
            AiAnalysisResponse response = copyFallback(fallback);
            response.setModelStatus("FORMAT_ERROR");
            return response;
        }
        try {
            JsonNode root = objectMapper.readTree(json);
            AiAnalysisResponse response = copyFallback(fallback);
            response.setSummary(text(root, "summary", response.getSummary()));
            response.setStrengths(list(root, "strengths", response.getStrengths()));
            response.setRisks(list(root, "risks", response.getRisks()));
            response.setConcentrationIssues(list(root, "concentrationIssues", response.getConcentrationIssues()));
            response.setAllocationObservations(list(root, "allocationObservations", response.getAllocationObservations()));
            response.setActionSuggestions(list(root, "actionSuggestions", response.getActionSuggestions()));
            response.setCommonPoints(list(root, "commonPoints", response.getCommonPoints()));
            response.setDifferences(list(root, "differences", response.getDifferences()));
            response.setRiskComparison(list(root, "riskComparison", response.getRiskComparison()));
            response.setCostComparison(list(root, "costComparison", response.getCostComparison()));
            response.setSuitableFor(list(root, "suitableFor", response.getSuitableFor()));
            response.setCautions(list(root, "cautions", response.getCautions()));
            response.setRiskLevel(text(root, "riskLevel", response.getRiskLevel()));
            return response;
        } catch (JsonProcessingException ex) {
            AiAnalysisResponse response = copyFallback(fallback);
            response.setModelStatus("FORMAT_ERROR");
            return response;
        }
    }

    private AiAnalysisResponse fallbackPortfolioDiagnosis(PortfolioDiagnosisResponse diagnosis, String dataAsOf) {
        AiAnalysisResponse response = base("当前账户组合诊断", dataAsOf);
        response.setSummary("已基于当前账户资产、持仓、集中度和风险匹配结果生成组合诊断。");
        response.setRiskLevel(diagnosis.getRiskSummary() == null ? null : diagnosis.getRiskSummary().getPortfolioRiskLevel());
        response.getStrengths().add("服务端已读取当前账户资产与持仓摘要，未使用客户端提交的资产数据。");
        response.getRisks().addAll(diagnosis.getWarnings().stream()
                .map(PortfolioDiagnosisWarning::getMessage)
                .filter(StringUtils::hasText)
                .toList());
        if (diagnosis.getConcentration() != null) {
            response.getConcentrationIssues().add("单一最高持仓占比 "
                    + percent(diagnosis.getConcentration().getMaxSingleHoldingWeight())
                    + "，前三持仓占比 " + percent(diagnosis.getConcentration().getTopThreeHoldingWeight()));
        }
        response.getAllocationObservations().addAll(diagnosis.getAssetAllocation().stream()
                .map(item -> item.getCategory() + " " + percent(item.getWeight()))
                .toList());
        response.getActionSuggestions().add("仅作为分析参考，后续交易仍需用户主动发起并通过适当性检查。");
        return response;
    }

    private AiAnalysisResponse fallbackRisk(RiskAssessmentResult result, String dataAsOf) {
        AiAnalysisResponse response = base("当前风险等级解释", dataAsOf);
        response.setSummary(StringUtils.hasText(result.getSummary()) ? result.getSummary() : "已读取当前正式风险测评结果。");
        response.setRiskLevel(result.getOfficialRiskLevel());
        response.getStrengths().add(safeText(result.getRiskCapacityDescription(), "风险承受能力说明暂不可用"));
        response.getRisks().addAll(result.getWarnings());
        response.getCautions().add("AI 解读不会修改正式风险等级，也不能绕过适当性检查。");
        response.getActionSuggestions().add("若测评已过期或信息变化，请先重新完成风险测评。");
        return response;
    }

    private AiAnalysisResponse fallbackAllocation(StrategyAdviceResult result, String dataAsOf) {
        AiAnalysisResponse response = base("资产配置建议", dataAsOf);
        response.setSummary(StringUtils.hasText(result.getSummary()) ? result.getSummary() : "已基于当前资产配置生成一般性建议。");
        response.setRiskLevel(result.getOfficialRiskLevel());
        response.getAllocationObservations().addAll(result.getCurrentAllocation().stream()
                .map(item -> item.getAssetClass() + " " + percent(item.getWeight()))
                .toList());
        response.getActionSuggestions().addAll(result.getMainObjectives());
        response.getCautions().addAll(result.getConstraints());
        response.getRisks().addAll(result.getWarnings());
        if (!"OK".equals(result.getStatus())) {
            response.getRisks().add("当前数据不足，无法生成完整配置建议。");
        }
        return response;
    }

    private AiAnalysisResponse fallbackProductComparison(List<PortfolioProductDetailResponse> products, String dataAsOf) {
        AiAnalysisResponse response = base("投顾产品比较", dataAsOf);
        response.setSummary("已基于 " + products.size() + " 个已上架投顾产品的服务端事实生成比较。");
        response.getCommonPoints().add("比较范围仅限当前选择的已上架产品。");
        response.getDifferences().addAll(products.stream()
                .map(item -> item.getProductName() + "：" + safeText(item.getProductType(), "类型未披露")
                        + "，风险等级 " + riskLevelForPrompt(item.getRiskLevel()))
                .toList());
        response.getCautions().add("比较结果不提供一键购买入口，购买仍需用户主动发起并通过适当性检查。");
        return response;
    }

    private AiAnalysisResponse base(String title, String dataAsOf) {
        AiAnalysisResponse response = new AiAnalysisResponse();
        response.setTitle(title);
        response.setDataAsOf(dataAsOf);
        response.setDisclaimer(DISCLAIMER);
        response.setModelStatus("FALLBACK");
        return response;
    }

    private AiAnalysisResponse copyFallback(AiAnalysisResponse source) {
        AiAnalysisResponse response = new AiAnalysisResponse();
        response.setTitle(source.getTitle());
        response.setSummary(source.getSummary());
        response.setStrengths(new ArrayList<>(source.getStrengths()));
        response.setRisks(new ArrayList<>(source.getRisks()));
        response.setConcentrationIssues(new ArrayList<>(source.getConcentrationIssues()));
        response.setAllocationObservations(new ArrayList<>(source.getAllocationObservations()));
        response.setActionSuggestions(new ArrayList<>(source.getActionSuggestions()));
        response.setCommonPoints(new ArrayList<>(source.getCommonPoints()));
        response.setDifferences(new ArrayList<>(source.getDifferences()));
        response.setRiskComparison(new ArrayList<>(source.getRiskComparison()));
        response.setCostComparison(new ArrayList<>(source.getCostComparison()));
        response.setSuitableFor(new ArrayList<>(source.getSuitableFor()));
        response.setCautions(new ArrayList<>(source.getCautions()));
        response.setRiskLevel(source.getRiskLevel());
        response.setDataAsOf(source.getDataAsOf());
        response.setDisclaimer(source.getDisclaimer());
        response.setModelStatus(source.getModelStatus());
        response.setContextSummary(source.getContextSummary());
        return response;
    }

    private AiContextSummary currentContextSummary(AuthenticatedClient client) {
        AiRiskContext context = riskContextService.latestFormalValid(client.getCustomerId()).orElse(null);
        return riskContextService.toSummary(context);
    }

    private List<Long> normalizeProductIds(List<Long> productIds) {
        if (productIds == null) {
            throw new BusinessException(400, "请选择需要比较的产品");
        }
        Set<Long> unique = new LinkedHashSet<>();
        for (Long productId : productIds) {
            if (productId != null && productId > 0) {
                unique.add(productId);
            }
        }
        if (unique.size() < 2 || unique.size() > 3) {
            throw new BusinessException(400, "产品比较请选择 2 到 3 个已上架产品");
        }
        return new ArrayList<>(unique);
    }

    private PortfolioProductDetailResponse requireListedProduct(Long productId) {
        PortfolioProductDetailResponse detail = portfolioProductService.getProductDetail(productId);
        if (detail == null || !"LISTED".equals(detail.getStatus())) {
            throw new BusinessException(404, "产品不存在或未上架");
        }
        return detail;
    }

    private String productComparisonContext(List<PortfolioProductDetailResponse> products) {
        StringBuilder builder = new StringBuilder(2048);
        for (PortfolioProductDetailResponse product : products) {
            builder.append("产品=").append(product.getProductName()).append('\n');
            builder.append("产品代码=").append(product.getProductCode()).append('\n');
            builder.append("风险等级=").append(riskLevelForPrompt(product.getRiskLevel())).append('\n');
            builder.append("产品类型=").append(product.getProductType()).append('\n');
            builder.append("投资期限=").append(product.getInvestmentHorizon()).append('\n');
            builder.append("最低持有天数=").append(product.getMinHoldingDays()).append('\n');
            builder.append("最低购买金额=").append(product.getRule() == null ? null : money(product.getRule().getMinBuyAmount())).append('\n');
            appendRiskMetric(builder, product.getRiskMetrics());
            appendAllocation(builder, product.getAssetAllocations());
            appendHoldings(builder, product.getHoldings());
            builder.append("---\n");
        }
        return builder.toString();
    }

    private void appendRiskMetric(StringBuilder builder, List<PortfolioProductRiskMetricResponse> metrics) {
        if (metrics == null || metrics.isEmpty()) {
            return;
        }
        PortfolioProductRiskMetricResponse latest = metrics.get(0);
        builder.append("年化收益=").append(percent(latest.getAnnualReturn())).append('\n');
        builder.append("最大回撤=").append(percent(latest.getMaxDrawdown())).append('\n');
        builder.append("年化波动=").append(percent(latest.getAnnualVolatility())).append('\n');
        builder.append("披露日期=").append(latest.getCalculationDate()).append('\n');
    }

    private void appendAllocation(StringBuilder builder, List<PortfolioProductAssetAllocationResponse> allocations) {
        if (allocations == null || allocations.isEmpty()) {
            return;
        }
        builder.append("资产配置=");
        builder.append(allocations.stream()
                .map(item -> item.getAssetType() + ":" + percent(item.getTargetRatio()))
                .toList());
        builder.append('\n');
    }

    private void appendHoldings(StringBuilder builder, List<PortfolioHoldingResponse> holdings) {
        if (holdings == null || holdings.isEmpty()) {
            return;
        }
        builder.append("成分基金=");
        builder.append(holdings.stream()
                .filter(Objects::nonNull)
                .limit(8)
                .map(item -> item.getFundName() + "(" + item.getFundType() + "," + riskLevelForPrompt(item.getRiskLevel())
                        + "," + percent(item.getTargetWeight()) + ")")
                .toList());
        builder.append('\n');
    }

    private AuthenticatedClient requireClient(String authorization) {
        AuthenticatedClient client = clientIdentityResolver.requireClient(authorization);
        if (client.getCustomerId() == null || client.getUserId() == null) {
            throw new BusinessException(403, "当前账号未绑定客户身份");
        }
        return client;
    }

    private String serializeFacts(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            return String.valueOf(value);
        }
    }

    private String extractJson(String answer) {
        if (!StringUtils.hasText(answer)) {
            return "";
        }
        String trimmed = answer.trim();
        int fenceStart = trimmed.indexOf("```");
        if (fenceStart >= 0) {
            int jsonStart = trimmed.indexOf('{', fenceStart);
            int fenceEnd = trimmed.indexOf("```", fenceStart + 3);
            if (jsonStart >= 0 && fenceEnd > jsonStart) {
                return trimmed.substring(jsonStart, fenceEnd).trim();
            }
        }
        int start = trimmed.indexOf('{');
        int end = trimmed.lastIndexOf('}');
        if (start >= 0 && end > start) {
            return trimmed.substring(start, end + 1);
        }
        return "";
    }

    private String text(JsonNode root, String field, String fallback) {
        JsonNode node = root.get(field);
        if (node == null || node.isNull()) {
            return fallback;
        }
        String value = node.asText();
        return StringUtils.hasText(value) ? value : fallback;
    }

    private List<String> list(JsonNode root, String field, List<String> fallback) {
        JsonNode node = root.get(field);
        if (node == null || !node.isArray()) {
            return fallback;
        }
        List<String> result = new ArrayList<>();
        for (JsonNode item : node) {
            String value = item.asText();
            if (StringUtils.hasText(value)) {
                result.add(value);
            }
        }
        return result.isEmpty() ? fallback : result;
    }

    private String safeText(String value, String fallback) {
        return StringUtils.hasText(value) ? value : fallback;
    }

    private String riskLevelForPrompt(String riskLevel) {
        if (!StringUtils.hasText(riskLevel)) {
            return "未披露";
        }
        return ClientLabelSupport.riskLevelLabel(riskLevel);
    }

    private String riskLevelForPrompt(Integer riskLevel) {
        return riskLevel == null ? "未披露" : riskLevelForPrompt("R" + riskLevel);
    }

    private String formatDataTime(OffsetDateTime dataTime) {
        return dataTime == null ? OffsetDateTime.now().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)
                : dataTime.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);
    }

    private String percent(BigDecimal value) {
        return value == null ? "暂无数据"
                : value.setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString() + "%";
    }

    private String money(BigDecimal value) {
        return value == null ? "暂无数据"
                : value.setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }

    private AiAnalysisResponse awaitCached(CompletableFuture<AiAnalysisResponse> future, StructuredRequestKey key) {
        try {
            return future.join();
        } catch (CompletionException ex) {
            Throwable cause = ex.getCause();
            log.warn("portfolio diagnosis cached request failed: customerId={}, clientRequestId={}, type={}",
                    maskCustomerId(key.customerId()), key.clientRequestId(),
                    cause == null ? ex.getClass().getSimpleName() : cause.getClass().getSimpleName());
            if (cause instanceof RuntimeException runtimeException) {
                throw runtimeException;
            }
            throw new BusinessException(500, "AI 分析暂时不可用，请稍后重试");
        }
    }

    private void cleanupPortfolioDiagnosisCache() {
        long now = System.currentTimeMillis();
        portfolioDiagnosisCache.entrySet().removeIf(entry ->
                entry.getValue().future().isDone()
                        && now - entry.getValue().createdAtMillis() > PORTFOLIO_DIAGNOSIS_CACHE_TTL_MS);
    }

    private String normalizeClientRequestId(String clientRequestId) {
        if (!StringUtils.hasText(clientRequestId)) {
            return "";
        }
        String normalized = clientRequestId.trim();
        return normalized.length() > 80 ? normalized.substring(0, 80) : normalized;
    }

    private AiAnalysisResponse copyAnalysis(AiAnalysisResponse source) {
        AiAnalysisResponse response = copyFallback(source);
        response.setConversationId(source.getConversationId());
        response.setMessageId(source.getMessageId());
        return response;
    }

    private boolean isTimeout(Throwable throwable) {
        Throwable current = throwable;
        while (current != null) {
            String message = current.getMessage();
            if (message != null) {
                String normalized = message.toLowerCase();
                if (normalized.contains("timeout") || normalized.contains("timed out")) {
                    return true;
                }
            }
            current = current.getCause();
        }
        return false;
    }

    private long elapsedMillis(long startedNanos) {
        return (System.nanoTime() - startedNanos) / 1_000_000L;
    }

    private String maskCustomerId(Long customerId) {
        if (customerId == null) {
            return "unknown";
        }
        return "c***" + Math.abs(customerId % 1000);
    }

    private String safeLogValue(String value) {
        return StringUtils.hasText(value) ? value : "none";
    }

    private record StructuredRequestKey(Long customerId, String scene, String clientRequestId) {
    }

    private record CachedStructuredAnalysis(CompletableFuture<AiAnalysisResponse> future, long createdAtMillis) {
    }
}
