package com.example.advisor.ai.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.advisor.ai.dto.AdvisorySceneAnalysis;
import com.example.advisor.ai.dto.AiChatRequest;
import com.example.advisor.ai.dto.FundDiagnosisResult;
import com.example.advisor.ai.dto.AiRiskContext;
import com.example.advisor.ai.dto.MarketAnalysisResult;
import com.example.advisor.ai.dto.PortfolioAssetAllocationItem;
import com.example.advisor.ai.dto.PortfolioDiagnosisResponse;
import com.example.advisor.ai.dto.PortfolioDiagnosisWarning;
import com.example.advisor.ai.dto.RiskAssessmentResult;
import com.example.advisor.ai.dto.StrategyAdviceResult;
import com.example.advisor.ai.enums.AiChatScene;
import com.example.advisor.ai.service.AiAdvisoryAnalysisService;
import com.example.advisor.ai.service.AiRiskContextService;
import com.example.advisor.ai.service.PortfolioDiagnosisService;
import com.example.advisor.ai.support.AiAdvisoryCalculator;
import com.example.advisor.client.service.ClientLabelSupport;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.fund.entity.Fund;
import com.example.advisor.fund.entity.FundCompany;
import com.example.advisor.fund.entity.FundHolding;
import com.example.advisor.fund.entity.FundNav;
import com.example.advisor.fund.entity.FundReturn;
import com.example.advisor.fund.entity.FundRiskMetric;
import com.example.advisor.fund.mapper.FundCompanyMapper;
import com.example.advisor.fund.mapper.FundHoldingMapper;
import com.example.advisor.fund.mapper.FundManagerMapper;
import com.example.advisor.fund.mapper.FundMapper;
import com.example.advisor.fund.mapper.FundNavMapper;
import com.example.advisor.fund.mapper.FundReturnMapper;
import com.example.advisor.fund.mapper.FundRiskMetricMapper;
import com.example.advisor.portfolio.dto.PortfolioProductDetailResponse;
import com.example.advisor.portfolio.dto.PortfolioProductRiskMetricResponse;
import com.example.advisor.portfolio.service.PortfolioProductService;
import com.example.advisor.trade.dto.WealthAccountResponse;
import com.example.advisor.trade.service.WealthAccountService;
import com.example.advisor.auth.dto.AuthenticatedClient;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AiAdvisoryAnalysisServiceImpl implements AiAdvisoryAnalysisService {

    private static final int MARKET_CONTEXT_LIMIT = 1800;
    private static final int FUND_CONTEXT_LIMIT = 2200;
    private static final int STRATEGY_CONTEXT_LIMIT = 2200;
    private static final int RISK_CONTEXT_LIMIT = 2000;
    private static final int FULL_NAV_LIMIT = 3700;
    private static final int MIN_PEER_SAMPLE = 5;

    private final FundMapper fundMapper;
    private final FundCompanyMapper fundCompanyMapper;
    private final FundManagerMapper fundManagerMapper;
    private final FundNavMapper fundNavMapper;
    private final FundReturnMapper fundReturnMapper;
    private final FundRiskMetricMapper fundRiskMetricMapper;
    private final FundHoldingMapper fundHoldingMapper;
    private final AiRiskContextService riskContextService;
    private final WealthAccountService wealthAccountService;
    private final PortfolioProductService portfolioProductService;
    private final PortfolioDiagnosisService portfolioDiagnosisService;
    private final AiAdvisoryCalculator calculator;

    @Override
    public AdvisorySceneAnalysis analyze(AiChatScene scene, AuthenticatedClient client, AiChatRequest request) {
        return switch (scene) {
            case MARKET_ANALYSIS -> {
                MarketAnalysisResult result = analyzeMarket();
                yield new AdvisorySceneAnalysis(scene, "market_analysis_context",
                        marketContext(result), result.getDataTime(), result);
            }
            case FUND_DIAGNOSIS, FUND_SCREENING -> {
                FundDiagnosisResult result = diagnoseFund(request == null ? null : request.getFundCode());
                yield new AdvisorySceneAnalysis(AiChatScene.FUND_DIAGNOSIS, "fund_diagnosis_context",
                        fundContext(result), result.getDataTime(), result);
            }
            case STRATEGY_ADVICE -> {
                StrategyAdviceResult result = adviseStrategy(client);
                yield new AdvisorySceneAnalysis(scene, "strategy_advice_context",
                        strategyContext(result), result.getDataTime(), result);
            }
            case RISK_ASSESSMENT -> {
                RiskAssessmentResult result = assessRisk(client);
                yield new AdvisorySceneAnalysis(scene, "risk_assessment_context",
                        riskContext(result), result.getDataTime(), result);
            }
            default -> throw new BusinessException(400, "AI 场景不需要结构化分析");
        };
    }

    private MarketAnalysisResult analyzeMarket() {
        MarketAnalysisResult result = new MarketAnalysisResult();
        result.setDataTime(OffsetDateTime.now());
        List<Fund> funds = fundMapper.selectList(new LambdaQueryWrapper<Fund>()
                        .orderByAsc(Fund::getFundType)
                        .orderByAsc(Fund::getFundCode))
                .stream()
                .filter(this::isRealFund)
                .toList();
        Map<Long, FundReturn> returns = latestReturns();
        Map<Long, FundRiskMetric> risks = latestRiskMetrics();
        Map<Long, FundNav> latestNavs = latestNavs(funds);

        List<FundReturn> usableReturns = funds.stream()
                .map(fund -> returns.get(fund.getId()))
                .filter(Objects::nonNull)
                .toList();
        List<FundRiskMetric> usableRisks = funds.stream()
                .map(fund -> risks.get(fund.getId()))
                .filter(Objects::nonNull)
                .toList();

        result.setStatus(funds.size() < 5 || usableReturns.size() < 3 ? "INSUFFICIENT_DATA" : "OK");
        result.setSummary("基于系统内基金样本的市场概览");
        result.setDataCoverage("系统内基金样本，不代表全市场或实时行情");
        result.setFundSampleCount(funds.size());
        result.setFundCategoryCount((int) funds.stream().map(this::fundTypeLabel).filter(StringUtils::hasText).distinct().count());
        result.setReturn1mMedian(calculator.median(usableReturns.stream().map(FundReturn::getReturn1m).toList()));
        result.setReturn3mMedian(calculator.median(usableReturns.stream().map(FundReturn::getReturn3m).toList()));
        result.setReturnDispersion(calculator.dispersion(usableReturns.stream()
                .map(item -> item.getReturn1m() != null ? item.getReturn1m() : item.getReturn3m())
                .toList()));
        result.setVolatilityMedian(calculator.median(usableRisks.stream().map(FundRiskMetric::getVolatility).toList()));
        result.setMaxDrawdownMedian(calculator.median(usableRisks.stream().map(FundRiskMetric::getMaxDrawdown).toList()));
        fillMarketBreadth(result, usableReturns);
        fillMarketDates(result, usableReturns, usableRisks, latestNavs.values().stream().toList());
        fillMarketCategorySignals(result, funds, returns, risks);
        fillMarketQualityWarnings(result, funds, usableReturns, usableRisks, latestNavs);
        result.getMetrics().put("fundSampleCount", result.getFundSampleCount());
        result.getMetrics().put("fundCategoryCount", result.getFundCategoryCount());
        putMetric(result.getMetrics(), "return1mMedian", result.getReturn1mMedian());
        putMetric(result.getMetrics(), "return3mMedian", result.getReturn3mMedian());
        putMetric(result.getMetrics(), "risingFundRatio", result.getRisingFundRatio());
        putMetric(result.getMetrics(), "fallingFundRatio", result.getFallingFundRatio());
        putMetric(result.getMetrics(), "returnDispersion", result.getReturnDispersion());
        putMetric(result.getMetrics(), "volatilityMedian", result.getVolatilityMedian());
        putMetric(result.getMetrics(), "maxDrawdownMedian", result.getMaxDrawdownMedian());
        return result;
    }

    private FundDiagnosisResult diagnoseFund(String fundCode) {
        if (!StringUtils.hasText(fundCode)) {
            throw new BusinessException(400, "基金诊断必须先选择基金并提交 fundCode");
        }
        Fund fund = fundMapper.selectOne(new LambdaQueryWrapper<Fund>()
                .eq(Fund::getFundCode, fundCode.trim())
                .last("LIMIT 1"));
        if (fund == null || !isRealFund(fund)) {
            throw new BusinessException(404, "基金不存在或不可诊断");
        }

        FundDiagnosisResult result = new FundDiagnosisResult();
        result.setStatus("OK");
        result.setDataTime(OffsetDateTime.now());
        result.setFundCode(fund.getFundCode());
        result.setFundName(fund.getFundName());
        result.setFundType(fundTypeLabel(fund));
        result.setCompanyName(companyName(fund.getCompanyId()));
        result.setManagerNames(defaultList(fundManagerMapper.selectManagerNamesByFundId(fund.getId())));
        result.setCurrentRiskLevel(fund.getRiskLevel() == null ? null : "R" + fund.getRiskLevel());

        List<FundNav> navs = navHistory(fund.getId());
        result.setNavHistoryLength(navs.size());
        result.setHistorySufficient(navs.size() >= 60);
        FundNav latestNav = navs.isEmpty() ? null : navs.get(navs.size() - 1);
        result.setNavStale(latestNav == null || latestNav.getNavDate() == null
                || latestNav.getNavDate().toLocalDate().isBefore(LocalDate.now().minusDays(15)));

        FundReturn latestReturn = latestReturn(fund.getId());
        FundRiskMetric latestRisk = latestRiskMetric(fund.getId());
        result.setReturn1m(firstNonNull(latestReturn == null ? null : latestReturn.getReturn1m(), calculator.periodReturn(navs, 30)));
        result.setReturn3m(firstNonNull(latestReturn == null ? null : latestReturn.getReturn3m(), calculator.periodReturn(navs, 90)));
        result.setReturn6m(firstNonNull(latestReturn == null ? null : latestReturn.getReturn6m(), calculator.periodReturn(navs, 180)));
        result.setReturn1y(firstNonNull(latestReturn == null ? null : latestReturn.getReturn1y(), calculator.periodReturn(navs, 365)));
        result.setAnnualizedVolatility(firstNonNull(calculator.annualizedVolatility(navs), latestRisk == null ? null : latestRisk.getVolatility()));
        result.setMaxDrawdown(firstNonNull(calculator.maxDrawdown(navs), latestRisk == null ? null : latestRisk.getMaxDrawdown()));
        result.setHoldingConcentration(holdingConcentration(fund.getId()));
        fillPeerRank(result, fund);
        fillFundDataDate(result, latestReturn, latestRisk, latestNav);
        fillFundWarnings(result);
        result.setSummary(fund.getFundName() + " 基于系统内基金资料、净值、收益和风险指标的诊断");
        putFundMetrics(result);
        return result;
    }

    private StrategyAdviceResult adviseStrategy(AuthenticatedClient client) {
        StrategyAdviceResult result = new StrategyAdviceResult();
        result.setDataTime(OffsetDateTime.now());
        AiRiskContext riskContext = riskContextService.latestFormalValid(client.getCustomerId()).orElse(null);
        String assessmentStatus = riskContext == null ? "NOT_ASSESSED" : "VALID";
        result.setRiskAssessmentStatus(assessmentStatus);
        result.setOfficialRiskLevel(riskContext == null ? null : riskContext.getRiskLevel());
        result.setOfficialRiskLevelLabel(riskContext == null ? null : riskContext.getRiskLevelLabel());
        result.setRiskScore(riskContext == null ? null : riskContext.getTotalScore());
        if (!"VALID".equals(assessmentStatus)) {
            result.setStatus("NEEDS_RISK_ASSESSMENT");
            result.setSummary("未取得有效风险测评，需先完成风险测评后再生成完整策略区间");
            result.getWarnings().add("请先完成或更新风险测评，本次不生成完整策略区间");
            return result;
        }

        PortfolioDiagnosisResponse diagnosis = portfolioDiagnosisService.diagnose(client);
        result.setStatus("OK");
        result.setSummary("基于有效风险等级和当前资产配置的非交易性策略方向");
        result.setCurrentAllocation(normalizeAllocation(diagnosis.getAssetAllocation()));
        result.setTargetRanges(calculator.targetRanges(riskContext.getRiskLevel()));
        result.setDeviations(buildDeviations(result.getCurrentAllocation(), result.getTargetRanges()));
        result.setConstraints(List.of(
                "仅提供资产类别层面的配置方向，不生成交易单",
                "不得自动调仓，不给出具体申购或赎回金额",
                "当前产品风险等级不得高于有效风险承受能力",
                "保留现金及货币类资产以满足流动性管理"));
        result.setMainObjectives(List.of("风险匹配", "分散化", "回撤控制", "流动性管理", "定期复评"));
        if (diagnosis.getHoldings().isEmpty()) {
            result.getDataQualityWarnings().add("当前持仓数据不足，配置偏离只能基于可用资产数据判断");
        }
        result.getWarnings().addAll(diagnosis.getWarnings().stream()
                .map(PortfolioDiagnosisWarning::getMessage)
                .filter(StringUtils::hasText)
                .toList());
        result.getMetrics().put("holdingCount", diagnosis.getAccountSummary().getHoldingCount());
        putMetric(result.getMetrics(), "totalAsset", diagnosis.getAccountSummary().getTotalAsset());
        putMetric(result.getMetrics(), "totalReturnRate", diagnosis.getAccountSummary().getTotalReturnRate());
        return result;
    }

    private RiskAssessmentResult assessRisk(AuthenticatedClient client) {
        RiskAssessmentResult result = new RiskAssessmentResult();
        result.setDataTime(OffsetDateTime.now());
        AiRiskContext riskContext = riskContextService.latestFormalValid(client.getCustomerId()).orElse(null);
        String status = riskContext == null ? "NOT_ASSESSED" : "VALID";
        result.setStatus(status);
        result.setAssessmentStatus(status);
        if (riskContext != null) {
            result.setAssessmentDate(riskContext.getAssessedAt());
            result.setExpireTime(riskContext.getValidUntil());
            result.setRiskScore(riskContext.getTotalScore());
            result.setOfficialRiskLevel(riskContext.getRiskLevel());
            result.setOfficialRiskLevelLabel(riskContext.getRiskLevelLabel());
            result.setRiskCapacityDescription(riskDescription(riskContext.getRiskLevel()));
        }
        if (client.getCustomerId() == null) {
            result.setStatus("INSUFFICIENT_DATA");
            result.setAssessmentStatus("INSUFFICIENT_DATA");
            result.setSummary("当前账号缺少客户身份，无法读取正式风险测评");
            result.getDataQualityWarnings().add("缺少客户身份");
            return result;
        }

        PortfolioDiagnosisResponse diagnosis = portfolioDiagnosisService.diagnose(client);
        result.setPortfolioRiskLevel(diagnosis.getRiskSummary() == null ? null : diagnosis.getRiskSummary().getPortfolioRiskLevel());
        result.setHighestProductRiskLevel(result.getPortfolioRiskLevel());
        result.setMatchResult(matchResult(result.getOfficialRiskLevel(), result.getPortfolioRiskLevel(), status));
        result.setConcentrationRisk(concentrationRisk(diagnosis.getConcentration()));
        fillLiquidityRisk(result, diagnosis);
        fillPortfolioMetricRisks(result, client.getCustomerId());
        result.setDataQualityRisk(diagnosis.getDataQualityWarnings().isEmpty() ? "未发现关键数据质量风险" : "存在数据质量提示");
        result.getDataQualityWarnings().addAll(diagnosis.getDataQualityWarnings());
        result.getWarnings().addAll(diagnosis.getWarnings().stream()
                .map(PortfolioDiagnosisWarning::getMessage)
                .filter(StringUtils::hasText)
                .toList());
        fillReassessmentReasons(result);
        result.setDimensions(List.of(
                dimension("正式风险等级", status, defaultText(result.getRiskCapacityDescription(), "数据暂不可用")),
                dimension("组合风险", riskDimensionLevel(result.getPortfolioRiskLevel()), defaultText(result.getPortfolioRiskLevel(), "数据暂不可用")),
                dimension("集中度风险", result.getConcentrationRisk(), result.getConcentrationRisk()),
                dimension("流动性风险", result.getLiquidityRisk(), result.getLiquidityRisk()),
                dimension("数据质量风险", result.getDataQualityRisk(), result.getDataQualityRisk())
        ));
        result.setSummary("正式风险等级来自现有风险测评，组合风险仅作为附加风险提示");
        result.getMetrics().put("assessmentStatus", result.getAssessmentStatus());
        putMetric(result.getMetrics(), "riskScore", result.getRiskScore());
        return result;
    }

    private Map<Long, FundReturn> latestReturns() {
        return fundReturnMapper.selectList(new LambdaQueryWrapper<FundReturn>()
                        .orderByDesc(FundReturn::getReturnDate)
                        .orderByDesc(FundReturn::getId))
                .stream()
                .collect(Collectors.toMap(FundReturn::getFundId, Function.identity(), (left, right) -> left, LinkedHashMap::new));
    }

    private Map<Long, FundRiskMetric> latestRiskMetrics() {
        return fundRiskMetricMapper.selectList(new LambdaQueryWrapper<FundRiskMetric>()
                        .orderByDesc(FundRiskMetric::getMetricDate)
                        .orderByDesc(FundRiskMetric::getId))
                .stream()
                .collect(Collectors.toMap(FundRiskMetric::getFundId, Function.identity(), (left, right) -> left, LinkedHashMap::new));
    }

    private Map<Long, FundNav> latestNavs(List<Fund> funds) {
        Map<Long, FundNav> result = new LinkedHashMap<>();
        for (Fund fund : funds) {
            FundNav nav = fundNavMapper.selectOne(new LambdaQueryWrapper<FundNav>()
                    .eq(FundNav::getFundId, fund.getId())
                    .orderByDesc(FundNav::getNavDate)
                    .orderByDesc(FundNav::getId)
                    .last("LIMIT 1"));
            if (nav != null) {
                result.put(fund.getId(), nav);
            }
        }
        return result;
    }

    private FundReturn latestReturn(Long fundId) {
        return fundReturnMapper.selectOne(new LambdaQueryWrapper<FundReturn>()
                .eq(FundReturn::getFundId, fundId)
                .orderByDesc(FundReturn::getReturnDate)
                .orderByDesc(FundReturn::getId)
                .last("LIMIT 1"));
    }

    private FundRiskMetric latestRiskMetric(Long fundId) {
        return fundRiskMetricMapper.selectOne(new LambdaQueryWrapper<FundRiskMetric>()
                .eq(FundRiskMetric::getFundId, fundId)
                .orderByDesc(FundRiskMetric::getMetricDate)
                .orderByDesc(FundRiskMetric::getId)
                .last("LIMIT 1"));
    }

    private List<FundNav> navHistory(Long fundId) {
        List<FundNav> records = new ArrayList<>(fundNavMapper.selectList(new LambdaQueryWrapper<FundNav>()
                .eq(FundNav::getFundId, fundId)
                .orderByDesc(FundNav::getNavDate)
                .last("LIMIT " + FULL_NAV_LIMIT)));
        Collections.reverse(records);
        return records;
    }

    private void fillMarketBreadth(MarketAnalysisResult result, List<FundReturn> returns) {
        List<BigDecimal> values = returns.stream()
                .map(item -> item.getReturn1m() != null ? item.getReturn1m() : item.getReturn3m())
                .filter(Objects::nonNull)
                .toList();
        if (values.isEmpty()) {
            result.getDataQualityWarnings().add("缺少可用于市场广度统计的收益数据");
            return;
        }
        long rising = values.stream().filter(value -> value.compareTo(BigDecimal.ZERO) > 0).count();
        long falling = values.stream().filter(value -> value.compareTo(BigDecimal.ZERO) < 0).count();
        result.setRisingFundRatio(BigDecimal.valueOf(rising).multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(values.size()), 6, RoundingMode.HALF_UP));
        result.setFallingFundRatio(BigDecimal.valueOf(falling).multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(values.size()), 6, RoundingMode.HALF_UP));
    }

    private void fillMarketDates(MarketAnalysisResult result, List<FundReturn> returns,
                                 List<FundRiskMetric> risks, List<FundNav> navs) {
        List<LocalDate> dates = new ArrayList<>();
        returns.stream().map(FundReturn::getReturnDate).filter(Objects::nonNull).forEach(dates::add);
        risks.stream().map(FundRiskMetric::getMetricDate).filter(Objects::nonNull).forEach(dates::add);
        navs.stream()
                .map(FundNav::getNavDate)
                .filter(Objects::nonNull)
                .map(LocalDateTime::toLocalDate)
                .forEach(dates::add);
        if (!dates.isEmpty()) {
            result.setDataStartDate(dates.stream().min(LocalDate::compareTo).orElse(null));
            result.setDataEndDate(dates.stream().max(LocalDate::compareTo).orElse(null));
        }
    }

    private void fillMarketCategorySignals(MarketAnalysisResult result, List<Fund> funds,
                                           Map<Long, FundReturn> returns, Map<Long, FundRiskMetric> risks) {
        Map<String, List<Fund>> grouped = funds.stream()
                .collect(Collectors.groupingBy(this::fundTypeLabel, LinkedHashMap::new, Collectors.toList()));
        List<MarketAnalysisResult.CategorySignal> signals = grouped.entrySet().stream()
                .map(entry -> categorySignal(entry.getKey(), entry.getValue(), returns, risks))
                .filter(signal -> signal.getSampleCount() != null && signal.getSampleCount() > 0)
                .toList();
        result.setStrongCategories(signals.stream()
                .filter(signal -> signal.getReturn1mMedian() != null || signal.getReturn3mMedian() != null)
                .sorted(Comparator.comparing((MarketAnalysisResult.CategorySignal signal) ->
                        firstNonNull(signal.getReturn1mMedian(), signal.getReturn3mMedian(), BigDecimal.valueOf(-999))).reversed())
                .limit(3)
                .toList());
        result.setRiskCategories(signals.stream()
                .filter(signal -> signal.getVolatilityMedian() != null || signal.getMaxDrawdownMedian() != null)
                .sorted(Comparator.comparing((MarketAnalysisResult.CategorySignal signal) ->
                        riskScore(signal.getVolatilityMedian(), signal.getMaxDrawdownMedian())).reversed())
                .limit(3)
                .toList());
    }

    private MarketAnalysisResult.CategorySignal categorySignal(String category, List<Fund> funds,
                                                              Map<Long, FundReturn> returns,
                                                              Map<Long, FundRiskMetric> risks) {
        MarketAnalysisResult.CategorySignal signal = new MarketAnalysisResult.CategorySignal();
        signal.setCategory(category);
        signal.setSampleCount(funds.size());
        List<FundReturn> categoryReturns = funds.stream().map(fund -> returns.get(fund.getId())).filter(Objects::nonNull).toList();
        List<FundRiskMetric> categoryRisks = funds.stream().map(fund -> risks.get(fund.getId())).filter(Objects::nonNull).toList();
        signal.setReturn1mMedian(calculator.median(categoryReturns.stream().map(FundReturn::getReturn1m).toList()));
        signal.setReturn3mMedian(calculator.median(categoryReturns.stream().map(FundReturn::getReturn3m).toList()));
        signal.setVolatilityMedian(calculator.median(categoryRisks.stream().map(FundRiskMetric::getVolatility).toList()));
        signal.setMaxDrawdownMedian(calculator.median(categoryRisks.stream().map(FundRiskMetric::getMaxDrawdown).toList()));
        signal.setReason("系统内同类基金样本统计");
        return signal;
    }

    private void fillMarketQualityWarnings(MarketAnalysisResult result, List<Fund> funds, List<FundReturn> returns,
                                           List<FundRiskMetric> risks, Map<Long, FundNav> navs) {
        if (funds.size() < 5) {
            result.getDataQualityWarnings().add("基金样本不足，市场概览仅供数据检查参考");
        }
        if (returns.size() < funds.size()) {
            result.getDataQualityWarnings().add("部分基金缺少阶段收益，未将缺失值按 0 处理");
        }
        if (risks.size() < funds.size()) {
            result.getDataQualityWarnings().add("部分基金缺少波动或回撤指标");
        }
        if (navs.size() < funds.size()) {
            result.getDataQualityWarnings().add("部分基金缺少最新净值");
        }
        if (result.getDataEndDate() == null || result.getDataEndDate().isBefore(LocalDate.now().minusDays(30))) {
            result.getDataQualityWarnings().add("系统内基金数据可能陈旧");
        }
        result.getWarnings().add("不得将基金样本解读为全市场或实时行情");
        result.getWarnings().add("不输出宏观政策、新闻结论或立即买卖建议");
    }

    private void fillPeerRank(FundDiagnosisResult result, Fund fund) {
        Map<Long, FundReturn> returns = latestReturns();
        FundReturn targetReturn = returns.get(fund.getId());
        BigDecimal targetMetric = targetReturn == null ? null : firstNonNull(targetReturn.getReturn1y(), targetReturn.getReturn3m());
        if (targetMetric == null) {
            result.setPeerRankingStatus("UNAVAILABLE");
            result.getMissingItems().add("同类排名收益指标");
            return;
        }
        List<PeerReturn> peers = fundMapper.selectList(new LambdaQueryWrapper<Fund>()
                        .eq(Fund::getFundType, fund.getFundType()))
                .stream()
                .filter(this::isRealFund)
                .map(peer -> {
                    FundReturn item = returns.get(peer.getId());
                    BigDecimal metric = item == null ? null : firstNonNull(item.getReturn1y(), item.getReturn3m());
                    return metric == null ? null : new PeerReturn(peer.getId(), metric);
                })
                .filter(Objects::nonNull)
                .sorted(Comparator.comparing(PeerReturn::metric).reversed())
                .toList();
        result.setPeerSampleCount(peers.size());
        if (peers.size() < MIN_PEER_SAMPLE) {
            result.setPeerRankingStatus("INSUFFICIENT_SAMPLE");
            result.getDataQualityWarnings().add("同类排名样本不足，排名不可用");
            return;
        }
        for (int i = 0; i < peers.size(); i++) {
            if (Objects.equals(peers.get(i).fundId(), fund.getId())) {
                int rank = i + 1;
                result.setPeerRank(rank);
                result.setPeerPercentile(BigDecimal.valueOf(peers.size() - rank + 1L)
                        .multiply(BigDecimal.valueOf(100))
                        .divide(BigDecimal.valueOf(peers.size()), 6, RoundingMode.HALF_UP));
                result.setPeerRankingStatus("AVAILABLE");
                return;
            }
        }
        result.setPeerRankingStatus("UNAVAILABLE");
    }

    private void fillFundDataDate(FundDiagnosisResult result, FundReturn latestReturn,
                                  FundRiskMetric latestRisk, FundNav latestNav) {
        List<LocalDate> dates = new ArrayList<>();
        if (latestReturn != null && latestReturn.getReturnDate() != null) {
            dates.add(latestReturn.getReturnDate());
        }
        if (latestRisk != null && latestRisk.getMetricDate() != null) {
            dates.add(latestRisk.getMetricDate());
        }
        if (latestNav != null && latestNav.getNavDate() != null) {
            dates.add(latestNav.getNavDate().toLocalDate());
        }
        LocalDate dataDate = dates.stream().max(LocalDate::compareTo).orElse(null);
        result.setDataDate(dataDate);
    }

    private void fillFundWarnings(FundDiagnosisResult result) {
        if (Boolean.FALSE.equals(result.getHistorySufficient())) {
            result.getDataQualityWarnings().add("净值历史不足，长期收益和波动指标可能不可用");
        }
        if (Boolean.TRUE.equals(result.getNavStale())) {
            result.getDataQualityWarnings().add("基金最新净值可能陈旧");
        }
        if (result.getReturn1m() == null) {
            result.getMissingItems().add("近 1 月收益");
        }
        if (result.getReturn3m() == null) {
            result.getMissingItems().add("近 3 月收益");
        }
        if (result.getReturn6m() == null) {
            result.getMissingItems().add("近 6 月收益");
        }
        if (result.getReturn1y() == null) {
            result.getMissingItems().add("近 1 年收益");
        }
        if (result.getAnnualizedVolatility() == null) {
            result.getMissingItems().add("年化波动率");
        }
        if (result.getMaxDrawdown() == null) {
            result.getMissingItems().add("最大回撤");
        }
        if (result.getFundScale() == null) {
            result.getMissingItems().add("基金规模");
            result.getDataQualityWarnings().add("基金规模字段在当前模型中暂不可用");
        }
        if (result.getHoldingConcentration() != null && result.getHoldingConcentration().compareTo(BigDecimal.valueOf(70)) > 0) {
            result.getWarnings().add("前十大持仓集中度较高");
        }
        result.getWarnings().add("基金诊断不包含买入、卖出、赎回、目标价格或收益承诺");
    }

    private void putFundMetrics(FundDiagnosisResult result) {
        putMetric(result.getMetrics(), "return1m", result.getReturn1m());
        putMetric(result.getMetrics(), "return3m", result.getReturn3m());
        putMetric(result.getMetrics(), "return6m", result.getReturn6m());
        putMetric(result.getMetrics(), "return1y", result.getReturn1y());
        putMetric(result.getMetrics(), "annualizedVolatility", result.getAnnualizedVolatility());
        putMetric(result.getMetrics(), "maxDrawdown", result.getMaxDrawdown());
        putMetric(result.getMetrics(), "holdingConcentration", result.getHoldingConcentration());
        result.getMetrics().put("navHistoryLength", result.getNavHistoryLength());
        result.getMetrics().put("peerRankingStatus", result.getPeerRankingStatus());
    }

    private BigDecimal holdingConcentration(Long fundId) {
        FundHolding latest = fundHoldingMapper.selectOne(new LambdaQueryWrapper<FundHolding>()
                .eq(FundHolding::getFundId, fundId)
                .orderByDesc(FundHolding::getReportDate)
                .last("LIMIT 1"));
        if (latest == null || latest.getReportDate() == null) {
            return null;
        }
        List<FundHolding> holdings = fundHoldingMapper.selectList(new LambdaQueryWrapper<FundHolding>()
                .eq(FundHolding::getFundId, fundId)
                .eq(FundHolding::getReportDate, latest.getReportDate())
                .orderByDesc(FundHolding::getRatio)
                .last("LIMIT 10"));
        if (holdings.isEmpty()) {
            return null;
        }
        return calculator.scale(holdings.stream()
                .map(FundHolding::getRatio)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add));
    }

    private List<StrategyAdviceResult.AllocationItem> normalizeAllocation(List<PortfolioAssetAllocationItem> allocation) {
        Map<String, BigDecimal> grouped = new LinkedHashMap<>();
        for (PortfolioAssetAllocationItem item : defaultList(allocation)) {
            String assetClass = standardAssetClass(item.getCategory());
            grouped.merge(assetClass, item.getWeight() == null ? BigDecimal.ZERO : item.getWeight(), BigDecimal::add);
        }
        Set<String> required = new LinkedHashSet<>(List.of("权益类", "固收类", "现金及货币类", "其他类"));
        required.forEach(assetClass -> grouped.putIfAbsent(assetClass, BigDecimal.ZERO));
        return grouped.entrySet().stream()
                .map(entry -> {
                    StrategyAdviceResult.AllocationItem item = new StrategyAdviceResult.AllocationItem();
                    item.setAssetClass(entry.getKey());
                    item.setWeight(calculator.scale(entry.getValue()));
                    return item;
                })
                .toList();
    }

    private List<StrategyAdviceResult.AllocationDeviation> buildDeviations(
            List<StrategyAdviceResult.AllocationItem> current,
            List<StrategyAdviceResult.TargetRange> targetRanges) {
        Map<String, BigDecimal> currentMap = current.stream()
                .collect(Collectors.toMap(StrategyAdviceResult.AllocationItem::getAssetClass,
                        item -> item.getWeight() == null ? BigDecimal.ZERO : item.getWeight(),
                        BigDecimal::add,
                        LinkedHashMap::new));
        return targetRanges.stream().map(range -> {
            BigDecimal weight = currentMap.getOrDefault(range.getAssetClass(), BigDecimal.ZERO);
            StrategyAdviceResult.AllocationDeviation deviation = new StrategyAdviceResult.AllocationDeviation();
            deviation.setAssetClass(range.getAssetClass());
            deviation.setCurrentWeight(calculator.scale(weight));
            deviation.setTargetLower(range.getLower());
            deviation.setTargetUpper(range.getUpper());
            if (weight.compareTo(range.getLower()) < 0) {
                deviation.setStatus("BELOW_RANGE");
                deviation.setDeviation(calculator.scale(weight.subtract(range.getLower())));
            } else if (weight.compareTo(range.getUpper()) > 0) {
                deviation.setStatus("ABOVE_RANGE");
                deviation.setDeviation(calculator.scale(weight.subtract(range.getUpper())));
            } else {
                deviation.setStatus("IN_RANGE");
                deviation.setDeviation(BigDecimal.ZERO.setScale(6, RoundingMode.HALF_UP));
            }
            return deviation;
        }).toList();
    }

    private void fillLiquidityRisk(RiskAssessmentResult result, PortfolioDiagnosisResponse diagnosis) {
        BigDecimal totalAsset = diagnosis.getAccountSummary().getTotalAsset();
        BigDecimal cash = diagnosis.getAccountSummary().getAvailableCash();
        BigDecimal cashRatio = calculator.percent(cash, totalAsset);
        if (cashRatio == null) {
            result.setLiquidityRisk("数据暂不可用");
            return;
        }
        if (cashRatio.compareTo(BigDecimal.valueOf(5)) < 0) {
            result.setLiquidityRisk("现金及可用资金占比较低");
            result.getWarnings().add("流动性缓冲偏低");
        } else {
            result.setLiquidityRisk("流动性缓冲正常");
        }
        putMetric(result.getMetrics(), "cashRatio", cashRatio);
    }

    private void fillPortfolioMetricRisks(RiskAssessmentResult result, Long customerId) {
        List<PortfolioProductRiskMetricResponse> metrics = new ArrayList<>();
        for (WealthAccountResponse account : defaultList(wealthAccountService.listByCustomer(customerId))) {
            if (account.getProductId() == null) {
                continue;
            }
            try {
                PortfolioProductDetailResponse detail = portfolioProductService.getProductDetail(account.getProductId());
                if (detail != null && detail.getRiskMetrics() != null) {
                    metrics.addAll(detail.getRiskMetrics());
                }
            } catch (RuntimeException ignored) {
                result.getDataQualityWarnings().add("部分组合产品风险指标不可用");
            }
        }
        BigDecimal volatility = metrics.stream()
                .map(PortfolioProductRiskMetricResponse::getAnnualVolatility)
                .filter(Objects::nonNull)
                .max(BigDecimal::compareTo)
                .orElse(null);
        BigDecimal drawdown = metrics.stream()
                .map(PortfolioProductRiskMetricResponse::getMaxDrawdown)
                .filter(Objects::nonNull)
                .min(BigDecimal::compareTo)
                .orElse(null);
        result.setVolatilityRisk(volatility == null ? "数据暂不可用"
                : volatility.compareTo(BigDecimal.valueOf(20)) > 0 ? "组合波动偏高" : "组合波动可控");
        result.setDrawdownRisk(drawdown == null ? "数据暂不可用"
                : drawdown.abs().compareTo(BigDecimal.valueOf(20)) > 0 ? "组合回撤偏高" : "组合回撤可控");
        putMetric(result.getMetrics(), "portfolioAnnualVolatility", volatility);
        putMetric(result.getMetrics(), "portfolioMaxDrawdown", drawdown);
    }

    private void fillReassessmentReasons(RiskAssessmentResult result) {
        if ("EXPIRED".equals(result.getAssessmentStatus())) {
            result.getReassessmentReasons().add("风险测评已过期");
        }
        if ("NOT_ASSESSED".equals(result.getAssessmentStatus())) {
            result.getReassessmentReasons().add("尚未完成风险测评");
        }
        if ("MISMATCHED".equals(result.getMatchResult())) {
            result.getReassessmentReasons().add("当前组合风险高于正式风险承受能力");
        }
    }

    private String matchResult(String officialRiskLevel, String portfolioRiskLevel, String assessmentStatus) {
        if (!"VALID".equals(assessmentStatus)) {
            return "UNKNOWN";
        }
        if (!StringUtils.hasText(officialRiskLevel) || !StringUtils.hasText(portfolioRiskLevel)) {
            return "UNKNOWN";
        }
        return calculator.riskMatches(officialRiskLevel, portfolioRiskLevel) ? "MATCHED" : "MISMATCHED";
    }

    private String concentrationRisk(PortfolioDiagnosisResponse.Concentration concentration) {
        if (concentration == null) {
            return "数据暂不可用";
        }
        if (calculator.safe(concentration.getTopThreeHoldingWeight()).compareTo(BigDecimal.valueOf(70)) > 0
                || calculator.safe(concentration.getMaxSingleHoldingWeight()).compareTo(BigDecimal.valueOf(30)) > 0) {
            return "集中度偏高";
        }
        return "集中度可控";
    }

    private RiskAssessmentResult.RiskDimension dimension(String name, String level, String description) {
        RiskAssessmentResult.RiskDimension dimension = new RiskAssessmentResult.RiskDimension();
        dimension.setName(name);
        dimension.setLevel(level);
        dimension.setDescription(description);
        return dimension;
    }

    private String riskDimensionLevel(String riskLevel) {
        int value = calculator.riskValue(riskLevel);
        if (value >= 4) {
            return "偏高";
        }
        if (value > 0) {
            return "可控";
        }
        return "数据暂不可用";
    }

    private String riskDescription(String riskLevel) {
        int value = calculator.riskValue(riskLevel);
        return switch (value) {
            case 1 -> "低风险承受能力";
            case 2 -> "中低风险承受能力";
            case 3 -> "中等风险承受能力";
            case 4 -> "中高风险承受能力";
            case 5 -> "高风险承受能力";
            default -> null;
        };
    }

    private String standardAssetClass(String label) {
        String value = defaultText(label, "").toUpperCase();
        if (value.contains("EQUITY") || value.contains("STOCK") || labelContains(label, "权益", "股票", "混合")) {
            return "权益类";
        }
        if (value.contains("BOND") || value.contains("FIXED") || labelContains(label, "固收", "债")) {
            return "固收类";
        }
        if (value.contains("MONEY") || value.contains("CASH") || labelContains(label, "现金", "货币")) {
            return "现金及货币类";
        }
        return "其他类";
    }

    private boolean labelContains(String value, String... needles) {
        if (!StringUtils.hasText(value)) {
            return false;
        }
        for (String needle : needles) {
            if (value.contains(needle)) {
                return true;
            }
        }
        return false;
    }

    private boolean isRealFund(Fund fund) {
        if (fund == null) {
            return false;
        }
        String joined = (defaultText(fund.getFundCode(), "") + " " + defaultText(fund.getFundName(), "")).toLowerCase();
        return !(joined.contains("demo") || joined.contains("test") || joined.contains("e2e")
                || joined.contains("mock") || joined.contains("random"));
    }

    private String fundTypeLabel(Fund fund) {
        return StringUtils.hasText(fund.getFundType()) ? ClientLabelSupport.fundTypeLabel(fund.getFundType()) : "其他类型";
    }

    private String companyName(Long companyId) {
        if (companyId == null) {
            return null;
        }
        FundCompany company = fundCompanyMapper.selectById(companyId);
        return company == null ? null : company.getCompanyName();
    }

    @SafeVarargs
    private final <T> T firstNonNull(T... values) {
        for (T value : values) {
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    private BigDecimal riskScore(BigDecimal volatility, BigDecimal maxDrawdown) {
        BigDecimal result = BigDecimal.ZERO;
        if (volatility != null) {
            result = result.add(volatility.abs());
        }
        if (maxDrawdown != null) {
            result = result.add(maxDrawdown.abs());
        }
        return result;
    }

    private void putMetric(Map<String, Object> metrics, String key, Object value) {
        if (value != null) {
            metrics.put(key, value);
        }
    }

    private String marketContext(MarketAnalysisResult result) {
        StringBuilder builder = new StringBuilder();
        append(builder, "场景", "基于系统内基金样本的市场概览");
        append(builder, "数据范围", dateRange(result.getDataStartDate(), result.getDataEndDate()));
        append(builder, "样本", result.getFundSampleCount() + "只基金, " + result.getFundCategoryCount() + "个分类");
        append(builder, "核心指标", joinParts(
                labeled("近1月收益中位数", percent(result.getReturn1mMedian())),
                labeled("近3月收益中位数", percent(result.getReturn3mMedian())),
                labeled("上涨比例", percent(result.getRisingFundRatio())),
                labeled("下跌比例", percent(result.getFallingFundRatio())),
                labeled("收益分化", percent(result.getReturnDispersion())),
                labeled("波动中位数", percent(result.getVolatilityMedian())),
                labeled("最大回撤中位数", percent(result.getMaxDrawdownMedian()))));
        appendCategorySignals(builder, "较强类别", result.getStrongCategories());
        appendCategorySignals(builder, "风险类别", result.getRiskCategories());
        append(builder, "风险信号", String.join("; ", result.getWarnings()));
        append(builder, "数据质量", String.join("; ", result.getDataQualityWarnings()));
        return limit(builder.toString(), MARKET_CONTEXT_LIMIT);
    }

    private String fundContext(FundDiagnosisResult result) {
        StringBuilder builder = new StringBuilder();
        append(builder, "基金", joinParts(result.getFundCode(), result.getFundName(), result.getFundType()));
        append(builder, "管理人", joinParts(result.getCompanyName(), String.join("/", result.getManagerNames())));
        append(builder, "数据日期", result.getDataDate() == null ? null : result.getDataDate().toString());
        append(builder, "收益", joinParts(
                labeled("1月", percent(result.getReturn1m())),
                labeled("3月", percent(result.getReturn3m())),
                labeled("6月", percent(result.getReturn6m())),
                labeled("1年", percent(result.getReturn1y()))));
        append(builder, "风险", joinParts(
                labeled("年化波动", percent(result.getAnnualizedVolatility())),
                labeled("最大回撤", percent(result.getMaxDrawdown())),
                labeled("风险等级", result.getCurrentRiskLevel()),
                labeled("持仓集中度", percent(result.getHoldingConcentration()))));
        append(builder, "同类位置", joinParts(
                labeled("状态", result.getPeerRankingStatus()),
                labeled("排名", result.getPeerRank() == null ? null : result.getPeerRank() + "/" + result.getPeerSampleCount()),
                labeled("百分位", percent(result.getPeerPercentile()))));
        append(builder, "数据完整性", joinParts(
                labeled("净值长度", String.valueOf(result.getNavHistoryLength())),
                labeled("历史充足", String.valueOf(result.getHistorySufficient())),
                labeled("净值陈旧", String.valueOf(result.getNavStale())),
                labeled("缺失项", String.join("/", result.getMissingItems()))));
        append(builder, "风险提示", String.join("; ", result.getWarnings()));
        append(builder, "数据质量", String.join("; ", result.getDataQualityWarnings()));
        return limit(builder.toString(), FUND_CONTEXT_LIMIT);
    }

    private String strategyContext(StrategyAdviceResult result) {
        StringBuilder builder = new StringBuilder();
        append(builder, "状态", result.getStatus());
        append(builder, "有效风险等级", riskLevelText(result.getOfficialRiskLevel(), result.getOfficialRiskLevelLabel()));
        append(builder, "风险评分", scoreText(result.getRiskScore()));
        append(builder, "当前配置", result.getCurrentAllocation().stream()
                .map(item -> labeled(item.getAssetClass(), percent(item.getWeight())))
                .filter(StringUtils::hasText)
                .collect(Collectors.joining("; ")));
        append(builder, "建议区间", result.getTargetRanges().stream()
                .map(item -> item.getAssetClass() + " " + percent(item.getLower()) + "-" + percent(item.getUpper()))
                .collect(Collectors.joining("; ")));
        append(builder, "偏离", result.getDeviations().stream()
                .map(item -> item.getAssetClass() + "=" + item.getStatus() + "(" + percent(item.getDeviation()) + ")")
                .collect(Collectors.joining("; ")));
        append(builder, "目标", String.join("; ", result.getMainObjectives()));
        append(builder, "约束", String.join("; ", result.getConstraints()));
        append(builder, "数据质量", String.join("; ", result.getDataQualityWarnings()));
        append(builder, "说明", "仅解释 Java 规则结果, 不得推荐具体基金或交易金额");
        return limit(builder.toString(), STRATEGY_CONTEXT_LIMIT);
    }

    private String riskContext(RiskAssessmentResult result) {
        StringBuilder builder = new StringBuilder();
        append(builder, "测评状态", result.getAssessmentStatus());
        append(builder, "正式风险等级", riskLevelText(result.getOfficialRiskLevel(), result.getOfficialRiskLevelLabel()));
        append(builder, "风险评分", scoreText(result.getRiskScore()));
        append(builder, "组合风险", result.getPortfolioRiskLevel());
        append(builder, "最高产品风险", result.getHighestProductRiskLevel());
        append(builder, "匹配结论", result.getMatchResult());
        append(builder, "风险维度", joinParts(
                labeled("集中度", result.getConcentrationRisk()),
                labeled("波动", result.getVolatilityRisk()),
                labeled("回撤", result.getDrawdownRisk()),
                labeled("流动性", result.getLiquidityRisk()),
                labeled("数据质量", result.getDataQualityRisk())));
        append(builder, "重测原因", String.join("; ", result.getReassessmentReasons()));
        append(builder, "主要警告", String.join("; ", result.getWarnings()));
        append(builder, "数据质量", String.join("; ", result.getDataQualityWarnings()));
        append(builder, "说明", "组合风险只能作为附加风险警告, 不得修改正式风险等级");
        return limit(builder.toString(), RISK_CONTEXT_LIMIT);
    }

    private void appendCategorySignals(StringBuilder builder, String label, List<MarketAnalysisResult.CategorySignal> signals) {
        append(builder, label, signals.stream()
                .map(signal -> signal.getCategory() + "(" + joinParts(
                        labeled("样本", String.valueOf(signal.getSampleCount())),
                        labeled("1月", percent(signal.getReturn1mMedian())),
                        labeled("3月", percent(signal.getReturn3mMedian())),
                        labeled("波动", percent(signal.getVolatilityMedian())),
                        labeled("回撤", percent(signal.getMaxDrawdownMedian()))) + ")")
                .collect(Collectors.joining("; ")));
    }

    private void append(StringBuilder builder, String label, String value) {
        if (StringUtils.hasText(value)) {
            builder.append(label).append("=").append(value).append('\n');
        }
    }

    private String labeled(String label, String value) {
        return StringUtils.hasText(value) ? label + ":" + value : null;
    }

    private String joinParts(String... values) {
        return java.util.Arrays.stream(values)
                .filter(StringUtils::hasText)
                .collect(Collectors.joining("|"));
    }

    private String percent(BigDecimal value) {
        return value == null ? null : value.setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString() + "%";
    }

    private String scoreText(BigDecimal value) {
        return value == null ? null : value.setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString() + "/100";
    }

    private String riskLevelText(String riskLevel, String riskLevelLabel) {
        if (StringUtils.hasText(riskLevelLabel) && StringUtils.hasText(riskLevel)) {
            return riskLevelLabel + "(" + riskLevel + ")";
        }
        return StringUtils.hasText(riskLevelLabel) ? riskLevelLabel : riskLevel;
    }

    private String dateRange(LocalDate start, LocalDate end) {
        if (start == null && end == null) {
            return null;
        }
        return defaultText(start == null ? null : start.toString(), "未知") + "至"
                + defaultText(end == null ? null : end.toString(), "未知");
    }

    private String limit(String value, int maxChars) {
        if (value == null || value.length() <= maxChars) {
            return value == null ? "" : value.trim();
        }
        return value.substring(0, Math.max(0, maxChars - 18)).trim() + "\n说明=上下文已压缩";
    }

    private <T> List<T> defaultList(List<T> list) {
        return list == null ? List.of() : list;
    }

    private String defaultText(String value, String fallback) {
        return StringUtils.hasText(value) ? value : fallback;
    }

    private record PeerReturn(Long fundId, BigDecimal metric) {
    }
}
