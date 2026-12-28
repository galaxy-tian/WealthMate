package com.example.advisor.strategy.service.impl;

import com.example.advisor.common.util.SearchText;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.strategy.dto.StrategyMonitorCheckResponse;
import com.example.advisor.strategy.dto.StrategyMonitorDetailResponse;
import com.example.advisor.strategy.dto.StrategyMonitorRuleRequest;
import com.example.advisor.strategy.dto.StrategyMonitorRuleResponse;
import com.example.advisor.strategy.dto.StrategyMonitorSummaryResponse;
import com.example.advisor.strategy.dto.StrategyWarningActionRequest;
import com.example.advisor.strategy.dto.StrategyWarningCreateRequest;
import com.example.advisor.strategy.dto.StrategyWarningDistributionResponse;
import com.example.advisor.strategy.dto.StrategyWarningHandleRequest;
import com.example.advisor.strategy.dto.StrategyWarningQueryRequest;
import com.example.advisor.strategy.dto.StrategyWarningResponse;
import com.example.advisor.strategy.dto.StrategyWarningTrendResponse;
import com.example.advisor.strategy.dto.StrategyWeightDeviationResponse;
import com.example.advisor.strategy.entity.Strategy;
import com.example.advisor.strategy.entity.StrategyBacktest;
import com.example.advisor.strategy.entity.StrategyBacktestResult;
import com.example.advisor.strategy.entity.StrategyMonitorRule;
import com.example.advisor.strategy.entity.StrategyRebalanceCheck;
import com.example.advisor.strategy.entity.StrategyWarning;
import com.example.advisor.strategy.entity.StrategyWarningHandleLog;
import com.example.advisor.strategy.mapper.StrategyBacktestMapper;
import com.example.advisor.strategy.mapper.StrategyBacktestResultMapper;
import com.example.advisor.strategy.mapper.StrategyMapper;
import com.example.advisor.strategy.mapper.StrategyMonitorRuleMapper;
import com.example.advisor.strategy.mapper.StrategyRebalanceCheckMapper;
import com.example.advisor.strategy.mapper.StrategyWarningHandleLogMapper;
import com.example.advisor.strategy.mapper.StrategyWarningMapper;
import com.example.advisor.strategy.service.StrategyRebalanceService;
import com.example.advisor.strategy.service.StrategyWarningService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class StrategyWarningServiceImpl implements StrategyWarningService {

    private static final Set<String> ACTIVE_WARNING_STATUSES = Set.of("OPEN", "ACKNOWLEDGED", "PROCESSING");
    private static final DateTimeFormatter WARNING_NO_FORMAT = DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS");

    private final StrategyWarningMapper strategyWarningMapper;
    private final StrategyWarningHandleLogMapper strategyWarningHandleLogMapper;
    private final StrategyMonitorRuleMapper strategyMonitorRuleMapper;
    private final org.springframework.jdbc.core.JdbcTemplate monitorDb;
    private final StrategyMapper strategyMapper;
    private final StrategyBacktestMapper strategyBacktestMapper;
    private final StrategyBacktestResultMapper strategyBacktestResultMapper;
    private final StrategyRebalanceCheckMapper strategyRebalanceCheckMapper;
    private final StrategyRebalanceService strategyRebalanceService;

    @Override
    public PageResult<StrategyWarningResponse> searchWarnings(StrategyWarningQueryRequest request) {
        Page<StrategyWarning> page = new Page<>(request.getPageNo(), request.getPageSize());
        LambdaQueryWrapper<StrategyWarning> wrapper = new LambdaQueryWrapper<StrategyWarning>()
                .eq(request.getStrategyId() != null, StrategyWarning::getStrategyId, request.getStrategyId())
                .eq(StringUtils.hasText(request.getWarningType()), StrategyWarning::getWarningType, normalizeNullable(request.getWarningType()))
                .eq(StringUtils.hasText(request.getWarningLevel()), StrategyWarning::getWarningLevel, normalizeNullable(request.getWarningLevel()))
                .eq(StringUtils.hasText(request.getWarningStatus()), StrategyWarning::getWarningStatus, normalizeNullable(request.getWarningStatus()))
                .eq(StringUtils.hasText(request.getStatus()), StrategyWarning::getWarningStatus, normalizeNullable(request.getStatus()))
                .and(StringUtils.hasText(request.getKeyword()), nested -> nested
                        .like(StrategyWarning::getWarningNo, SearchText.likeLiteral(request.getKeyword()))
                        .or()
                        .like(StrategyWarning::getWarningTitle, SearchText.likeLiteral(request.getKeyword()))
                        .or()
                        .like(StrategyWarning::getWarningContent, SearchText.likeLiteral(request.getKeyword())))
                .ge(request.getStartDate() != null, StrategyWarning::getTriggerTime,
                        request.getStartDate() == null ? null : request.getStartDate().atStartOfDay())
                .le(request.getEndDate() != null, StrategyWarning::getTriggerTime,
                        request.getEndDate() == null ? null : request.getEndDate().atTime(23, 59, 59))
                .orderByDesc(StrategyWarning::getTriggerTime)
                .orderByDesc(StrategyWarning::getWarningTime)
                .orderByDesc(StrategyWarning::getId);
        Page<StrategyWarning> resultPage = strategyWarningMapper.selectPage(page, wrapper);
        return PageResult.<StrategyWarningResponse>builder()
                .records(resultPage.getRecords().stream().map(this::toResponse).toList())
                .total(resultPage.getTotal())
                .pageNo(resultPage.getCurrent())
                .pageSize(resultPage.getSize())
                .build();
    }

    @Override
    public StrategyWarningResponse getWarning(Long id) {
        return toResponse(requireWarning(id));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createWarning(StrategyWarningCreateRequest request) {
        requireStrategy(request.getStrategyId());
        StrategyWarning warning = new StrategyWarning();
        warning.setWarningNo(generateWarningNo(request.getStrategyId()));
        warning.setStrategyId(request.getStrategyId());
        warning.setWarningType(normalizeRequired(request.getWarningType(), "warningType"));
        warning.setWarningLevel(normalizeRequired(request.getWarningLevel(), "warningLevel"));
        warning.setWarningTitle(titleOf(warning.getWarningType()));
        warning.setWarningContent(defaultText(request.getWarningMessage(), contentOf(warning.getWarningType())));
        warning.setWarningMessage(warning.getWarningContent());
        warning.setWarningStatus("OPEN");
        warning.setStatus("OPEN");
        warning.setTriggerTime(LocalDateTime.now());
        warning.setWarningTime(warning.getTriggerTime());
        int insertCount = strategyWarningMapper.insert(warning);
        if (insertCount != 1 || warning.getId() == null) {
            throw new BusinessException(500, "strategy warning create failed");
        }
        return warning.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void handleWarning(Long id, StrategyWarningHandleRequest request) {
        if (request == null || !StringUtils.hasText(request.getStatus())) {
            throw new BusinessException(400, "status cannot be blank");
        }
        String status = normalizeRequired(request.getStatus(), "status");
        if ("HANDLED".equals(status)) {
            status = "RESOLVED";
        }
        StrategyWarningActionRequest action = new StrategyWarningActionRequest();
        action.setHandleOpinion(request.getHandleOpinion());
        updateWarningStatus(id, status, "handle", action, false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public StrategyMonitorCheckResponse checkStrategy(Long strategyId) {
        StrategyMonitorDetailResponse monitor = getStrategyMonitor(strategyId);
        List<StrategyMonitorRule> rules = strategyMonitorRuleMapper.selectList(new LambdaQueryWrapper<StrategyMonitorRule>()
                .eq(StrategyMonitorRule::getStrategyId, strategyId)
                .eq(StrategyMonitorRule::getEnabled, true)
                .orderByAsc(StrategyMonitorRule::getId));
        List<StrategyWarningResponse> generated = new ArrayList<>();
        boolean trackRisk=rules.stream().anyMatch(row->"RISK_LEVEL_CHANGE".equals(normalizeNullable(row.getMonitorType())));
        BigDecimal changed=trackRisk?observeRisk(strategyId):null;
        for (StrategyMonitorRule rule : rules) {
            BigDecimal metric = "RISK_LEVEL_CHANGE".equals(normalizeNullable(rule.getMonitorType()))
                    ?changed:metricValue(rule.getMonitorType(), monitor);
            if (isTriggered(metric, rule.getThresholdValue(), rule.getComparisonOperator())) {
                StrategyWarning warning = createIfAbsent(strategyId, rule, metric);
                if (warning != null) {
                    generated.add(toResponse(warning));
                }
            }
        }
        StrategyMonitorCheckResponse response = new StrategyMonitorCheckResponse();
        response.setStrategyId(strategyId);
        response.setWarnings(generated);
        response.setGeneratedCount(generated.size());
        return response;
    }

    @Override
    public StrategyMonitorSummaryResponse getMonitorSummary() {
        List<Strategy> strategies = strategyMapper.selectList(new LambdaQueryWrapper<Strategy>()
                .eq(Strategy::getStatus, "ACTIVE")
                .orderByAsc(Strategy::getId));
        List<StrategyWarning> warnings = strategyWarningMapper.selectList(new LambdaQueryWrapper<StrategyWarning>()
                .orderByDesc(StrategyWarning::getTriggerTime)
                .orderByDesc(StrategyWarning::getWarningTime));
        LocalDate today = LocalDate.now();
        Set<Long> warningStrategyIds = warnings.stream()
                .filter(item -> ACTIVE_WARNING_STATUSES.contains(statusOf(item)))
                .map(StrategyWarning::getStrategyId)
                .collect(Collectors.toSet());

        StrategyMonitorSummaryResponse response = new StrategyMonitorSummaryResponse();
        response.setMonitoredStrategyCount(strategies.size());
        response.setWarningStrategyCount(warningStrategyIds.size());
        response.setNormalStrategyCount(Math.max(0, strategies.size() - warningStrategyIds.size()));
        response.setCriticalWarningCount(warnings.stream().filter(item -> Set.of("HIGH", "CRITICAL").contains(normalizeNullable(item.getWarningLevel()))).count());
        response.setTodayNewWarningCount(warnings.stream().filter(item -> {
            LocalDateTime time = timeOf(item);
            return time != null && time.toLocalDate().equals(today);
        }).count());
        response.setPendingWarningCount(warnings.stream().filter(item -> ACTIVE_WARNING_STATUSES.contains(statusOf(item))).count());
        response.setLevelDistribution(toDistribution(warnings, StrategyWarning::getWarningLevel));
        response.setTypeDistribution(toDistribution(warnings, StrategyWarning::getWarningType));
        response.setRiskStatusDistribution(toRiskDistribution(response.getNormalStrategyCount(), response.getWarningStrategyCount()));
        response.setWarningTrend(toWarningTrendItems(warnings));
        response.setDrawdownTrend(toMetricTrend("回撤趋势", "DRAWDOWN_LIMIT"));
        response.setDeviationTrend(toMetricTrend("偏离趋势", "ASSET_DEVIATION"));
        response.setStrategies(strategies.stream().limit(10).map(this::toStrategyMonitorItem).toList());
        return response;
    }

    @Override
    public StrategyMonitorDetailResponse getStrategyMonitor(Long strategyId) {
        Strategy strategy = requireStrategy(strategyId);
        StrategyBacktest latestBacktest = latestBacktest(strategyId);
        StrategyBacktestResult result = latestBacktest == null ? null : strategyBacktestResultMapper.selectOne(new LambdaQueryWrapper<StrategyBacktestResult>()
                .eq(StrategyBacktestResult::getBacktestId, latestBacktest.getId())
                .last("LIMIT 1"));
        StrategyWeightDeviationResponse deviation = strategyRebalanceService.getWeightDeviation(strategyId);

        StrategyMonitorDetailResponse response = new StrategyMonitorDetailResponse();
        response.setStrategyId(strategyId);
        response.setStrategyCode(strategy.getStrategyCode());
        response.setStrategyName(strategy.getStrategyName());
        response.setStatus(strategy.getStatus());
        response.setWeightDeviation(deviation);
        response.setMonitorRules(listMonitorRules(strategyId));
        response.setCurrentWarnings(strategyWarningMapper.selectList(new LambdaQueryWrapper<StrategyWarning>()
                        .eq(StrategyWarning::getStrategyId, strategyId)
                        .in(StrategyWarning::getWarningStatus, ACTIVE_WARNING_STATUSES)
                        .orderByDesc(StrategyWarning::getTriggerTime)
                        .last("LIMIT 10"))
                .stream().map(this::toResponse).toList());

        var performance=monitorDb.queryForList("""
            SELECT performance_date,daily_return,cumulative_return,nav_value
            FROM strategy_performance WHERE strategy_id=? ORDER BY performance_date DESC LIMIT 22
            """,strategyId);
        if(!performance.isEmpty()){
            var latest=performance.get(0);
            response.getReturnMetrics().setAsOf(latest.get("performance_date").toString());
            response.getReturnMetrics().setCumulativeReturn((BigDecimal)latest.get("cumulative_return"));
            response.getReturnMetrics().setDailyReturn((BigDecimal)latest.get("daily_return"));
            if(performance.size()==22){
                BigDecimal from=(BigDecimal)performance.get(21).get("nav_value");
                BigDecimal to=(BigDecimal)latest.get("nav_value");
                if(from!=null&&from.signum()>0&&to!=null)
                    response.getReturnMetrics().setReturn1m(to.divide(from,8,RoundingMode.HALF_UP).subtract(BigDecimal.ONE));
            }
        }
        var live=StrategyDaily.metrics(monitorDb,strategyId);
        response.getReturnMetrics().setAnnualReturn(live.annual());
        response.getReturnMetrics().setSharpeRatio(live.sharpe());
        response.getRiskMetrics().setMaxDrawdown(live.drawdown());
        response.getRiskMetrics().setAnnualVolatility(live.volatility());
        if(latestBacktest!=null)response.setBacktest(new StrategyMonitorDetailResponse.Backtest(
                latestBacktest.getId(),
                valueOr(result==null?null:result.getAnnualReturn(),latestBacktest.getAnnualReturn()),
                abs(valueOr(result==null?null:result.getMaxDrawdown(),latestBacktest.getMaxDrawdown())),
                valueOr(result==null?null:result.getAnnualVolatility(),latestBacktest.getVolatility()),
                valueOr(result==null?null:result.getSharpeRatio(),latestBacktest.getSharpeRatio())));
        response.getRiskMetrics().setCashRatio(deviation.getCashRatio());
        response.getRiskMetrics().setRiskLevel(strategy.getRiskLevel());
        if(!"UNAVAILABLE".equals(deviation.getRiskStatus())) {
        response.getConcentration().setMaxSingleFundWeight(deviation.getFundDeviations().stream()
                .map(item -> valueOr(item.getCurrentWeight(), BigDecimal.ZERO))
                .max(BigDecimal::compareTo)
                .orElse(BigDecimal.ZERO));
        response.getConcentration().setCompanyConcentration(maxGrouped(deviation, item -> item.getCompanyName()));
        response.getConcentration().setIndustryConcentration(maxGrouped(deviation, item -> item.getIndustryName()));
        }
        response.setMetricTrend(toStrategyMetricTrend(strategyId));
        return response;
    }

    @Override
    public List<StrategyMonitorRuleResponse> listMonitorRules(Long strategyId) {
        requireStrategy(strategyId);
        return strategyMonitorRuleMapper.selectList(new LambdaQueryWrapper<StrategyMonitorRule>()
                        .eq(StrategyMonitorRule::getStrategyId, strategyId)
                        .orderByAsc(StrategyMonitorRule::getId))
                .stream()
                .map(this::toRuleResponse)
                .toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createMonitorRule(Long strategyId, StrategyMonitorRuleRequest request) {
        requireStrategy(strategyId);
        StrategyMonitorRule rule = new StrategyMonitorRule();
        fillMonitorRule(rule, strategyId, request);
        strategyMonitorRuleMapper.insert(rule);
        return rule.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateMonitorRule(Long ruleId, StrategyMonitorRuleRequest request) {
        StrategyMonitorRule rule = strategyMonitorRuleMapper.selectById(ruleId);
        if (rule == null) {
            throw new BusinessException(404, "monitor rule does not exist");
        }
        fillMonitorRule(rule, rule.getStrategyId(), request);
        strategyMonitorRuleMapper.updateById(rule);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteMonitorRule(Long ruleId) {
        StrategyMonitorRule rule = strategyMonitorRuleMapper.selectById(ruleId);
        if (rule == null) {
            throw new BusinessException(404, "monitor rule does not exist");
        }
        strategyMonitorRuleMapper.deleteById(ruleId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public StrategyMonitorCheckResponse checkAllStrategies() {
        List<Strategy> strategies = strategyMapper.selectList(new LambdaQueryWrapper<Strategy>()
                .eq(Strategy::getStatus, "ACTIVE")
                .orderByAsc(Strategy::getId));
        StrategyMonitorCheckResponse response = new StrategyMonitorCheckResponse();
        response.setStrategyId(0L);
        List<StrategyWarningResponse> warnings = new ArrayList<>();
        for (Strategy strategy : strategies) {
            warnings.addAll(checkStrategy(strategy.getId()).getWarnings());
        }
        response.setWarnings(warnings);
        response.setGeneratedCount(warnings.size());
        return response;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void actionWarning(Long id, String action, StrategyWarningActionRequest request) {
        String normalized = normalizeRequired(action, "action").toLowerCase(Locale.ROOT);
        String targetStatus = switch (normalized) {
            case "acknowledge" -> "ACKNOWLEDGED";
            case "process" -> "PROCESSING";
            case "resolve" -> "RESOLVED";
            case "ignore" -> "IGNORED";
            case "close" -> "CLOSED";
            default -> throw new BusinessException(400, "unsupported warning action");
        };
        boolean requireOpinion = Set.of("resolve", "ignore", "close").contains(normalized);
        updateWarningStatus(id, targetStatus, normalized, request, requireOpinion);
    }

    @Override
    public List<StrategyWarningTrendResponse> getWarningTrend() {
        LocalDate start = LocalDate.now().minusDays(9);
        List<StrategyWarning> warnings = strategyWarningMapper.selectList(new LambdaQueryWrapper<StrategyWarning>()
                .ge(StrategyWarning::getTriggerTime, start.atStartOfDay()));
        Map<String, Long> grouped = warnings.stream()
                .collect(Collectors.groupingBy(item -> timeOf(item).toLocalDate() + "|" + defaultText(item.getWarningLevel(), "INFO"), LinkedHashMap::new, Collectors.counting()));
        List<StrategyWarningTrendResponse> responses = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            LocalDate date = start.plusDays(i);
            List<String> levels = List.of("INFO", "LOW", "MEDIUM", "HIGH", "CRITICAL");
            for (String level : levels) {
                StrategyWarningTrendResponse item = new StrategyWarningTrendResponse();
                item.setDate(date);
                item.setWarningLevel(level);
                item.setCount(grouped.getOrDefault(date + "|" + level, 0L));
                responses.add(item);
            }
        }
        return responses;
    }

    @Override
    public List<StrategyWarningDistributionResponse> getWarningDistribution() {
        List<StrategyWarning> warnings = strategyWarningMapper.selectList(new LambdaQueryWrapper<StrategyWarning>());
        List<StrategyWarningDistributionResponse> responses = new ArrayList<>();
        addWarningDistribution(responses, "level", warnings, StrategyWarning::getWarningLevel);
        addWarningDistribution(responses, "type", warnings, StrategyWarning::getWarningType);
        addWarningDistribution(responses, "status", warnings, this::statusOf);
        return responses;
    }

    private void updateWarningStatus(Long id, String targetStatus, String operation, StrategyWarningActionRequest request, boolean requireOpinion) {
        StrategyWarning warning = requireWarning(id);
        if (requireOpinion && (request == null || !StringUtils.hasText(request.getHandleOpinion()))) {
            throw new BusinessException(400, "handleOpinion cannot be blank");
        }
        String before = statusOf(warning);
        warning.setWarningStatus(targetStatus);
        warning.setStatus(targetStatus);
        var actor=com.example.advisor.auth.service.impl.WorkspaceAccess.requireOperator();
        warning.setHandledBy(actor.id());
        warning.setHandlerName(actor.name());
        warning.setHandleOpinion(request == null ? null : request.getHandleOpinion());
        warning.setHandledAt(LocalDateTime.now());
        strategyWarningMapper.updateById(warning);

        StrategyWarningHandleLog log = new StrategyWarningHandleLog();
        log.setWarningId(id);
        log.setBeforeStatus(before);
        log.setAfterStatus(targetStatus);
        log.setOperation(operation);
        log.setOpinion(warning.getHandleOpinion());
        log.setOperatorName(warning.getHandlerName());
        strategyWarningHandleLogMapper.insert(log);
    }

    private StrategyWarning createIfAbsent(Long strategyId, StrategyMonitorRule rule, BigDecimal metricValue) {
        StrategyWarning existing = strategyWarningMapper.selectOne(new LambdaQueryWrapper<StrategyWarning>()
                .eq(StrategyWarning::getStrategyId, strategyId)
                .eq(StrategyWarning::getWarningType, rule.getMonitorType())
                .in(StrategyWarning::getWarningStatus, ACTIVE_WARNING_STATUSES)
                .last("LIMIT 1"));
        if (existing != null) {
            return null;
        }
        StrategyWarning warning = new StrategyWarning();
        warning.setWarningNo(generateWarningNo(strategyId));
        warning.setStrategyId(strategyId);
        warning.setMonitorRuleId(rule.getId());
        warning.setWarningType(rule.getMonitorType());
        warning.setWarningLevel(rule.getWarningLevel());
        warning.setWarningTitle(titleOf(rule.getMonitorType()));
        warning.setWarningContent(contentOf(rule.getMonitorType()));
        warning.setWarningMessage(warning.getWarningContent());
        warning.setMetricValue(metricValue);
        warning.setThresholdValue(rule.getThresholdValue());
        warning.setWarningStatus("OPEN");
        warning.setStatus("OPEN");
        warning.setTriggerTime(LocalDateTime.now());
        warning.setWarningTime(warning.getTriggerTime());
        strategyWarningMapper.insert(warning);
        return warning;
    }

    private BigDecimal observeRisk(Long strategyId){
        String actual=monitorDb.queryForObject("SELECT risk_level FROM strategy WHERE id=? FOR UPDATE",String.class,strategyId);
        if(actual==null)return null;
        var prior=monitorDb.queryForList("SELECT risk_level FROM ua_strategy_risk_observation WHERE strategy_id=? FOR UPDATE",String.class,strategyId);
        monitorDb.update("""
            INSERT INTO ua_strategy_risk_observation(strategy_id,risk_level) VALUES(?,?)
            ON DUPLICATE KEY UPDATE previous_level=risk_level,risk_level=VALUES(risk_level),observed_at=CURRENT_TIMESTAMP(6)
            """,strategyId,actual);
        return prior.isEmpty()?null:BigDecimal.valueOf(actual.equals(prior.get(0))?0:1);
    }

    private BigDecimal missedQuotes(Long strategyId){
        return monitorDb.queryForObject("""
            SELECT IF(MAX(ref.d) IS NULL,NULL,SUM(CASE WHEN n.id IS NULL THEN 1 ELSE 0 END))
            FROM strategy_holding h CROSS JOIN (SELECT MAX(nav_date) d FROM ua_nav) ref
            LEFT JOIN ua_nav n ON n.fund_id=h.fund_id AND n.nav_date=ref.d
            WHERE h.strategy_id=? AND h.target_weight>0
            """,BigDecimal.class,strategyId);
    }

    private BigDecimal metricValue(String monitorType, StrategyMonitorDetailResponse monitor) {
        String type = normalizeNullable(monitorType);
        if ("UNAVAILABLE".equals(monitor.getWeightDeviation().getRiskStatus()) &&
                Set.of("FUND_CONCENTRATION","COMPANY_CONCENTRATION","INDUSTRY_CONCENTRATION","ASSET_DEVIATION","REBALANCE_REQUIRED","CASH_SHORTAGE").contains(type))
            return null;
        return switch (type) {
            case "RETURN_DROP" -> monitor.getReturnMetrics().getReturn1m();
            case "DRAWDOWN_LIMIT" -> abs(monitor.getRiskMetrics().getMaxDrawdown());
            case "VOLATILITY_LIMIT" -> monitor.getRiskMetrics().getAnnualVolatility();
            case "FUND_CONCENTRATION" -> valueOr(monitor.getConcentration().getMaxSingleFundWeight(), BigDecimal.ZERO);
            case "COMPANY_CONCENTRATION" -> valueOr(monitor.getConcentration().getCompanyConcentration(), BigDecimal.ZERO);
            case "INDUSTRY_CONCENTRATION" -> valueOr(monitor.getConcentration().getIndustryConcentration(), BigDecimal.ZERO);
            case "ASSET_DEVIATION", "REBALANCE_REQUIRED" -> valueOr(monitor.getWeightDeviation().getMaxAssetDeviation(), monitor.getWeightDeviation().getMaxDeviation());
            case "CASH_SHORTAGE" -> valueOr(monitor.getRiskMetrics().getCashRatio(), BigDecimal.ZERO);
            case "NAV_MISSING" -> missedQuotes(monitor.getStrategyId());
            default -> null;
        };
    }

    private boolean isTriggered(BigDecimal metric, BigDecimal threshold, String operator) {
        if(metric==null || threshold==null)return false;
        BigDecimal left = metric;
        BigDecimal right = valueOr(threshold, BigDecimal.ZERO);
        return switch (normalizeNullable(operator)) {
            case "GE" -> left.compareTo(right) >= 0;
            case "LT" -> left.compareTo(right) < 0;
            case "LE" -> left.compareTo(right) <= 0;
            case "ABS_GT" -> left.abs().compareTo(right) > 0;
            default -> left.compareTo(right) > 0;
        };
    }

    private void fillMonitorRule(StrategyMonitorRule rule, Long strategyId, StrategyMonitorRuleRequest request) {
        rule.setStrategyId(strategyId);
        rule.setRuleName(request.getRuleName().trim());
        rule.setMonitorType(normalizeRequired(request.getMonitorType(), "monitorType"));
        rule.setWarningLevel(normalizeRequired(request.getWarningLevel(), "warningLevel"));
        rule.setThresholdValue(valueOr(request.getThresholdValue(), BigDecimal.ZERO));
        rule.setComparisonOperator(normalizeRequired(request.getComparisonOperator(), "comparisonOperator"));
        rule.setConsecutiveDays(request.getConsecutiveDays() == null ? 1 : request.getConsecutiveDays());
        rule.setEnabled(request.getEnabled() == null || request.getEnabled());
    }

    private StrategyMonitorRuleResponse toRuleResponse(StrategyMonitorRule rule) {
        StrategyMonitorRuleResponse response = new StrategyMonitorRuleResponse();
        response.setRuleId(rule.getId());
        response.setStrategyId(rule.getStrategyId());
        response.setRuleName(rule.getRuleName());
        response.setMonitorType(rule.getMonitorType());
        response.setWarningLevel(rule.getWarningLevel());
        response.setThresholdValue(rule.getThresholdValue());
        response.setComparisonOperator(rule.getComparisonOperator());
        response.setConsecutiveDays(rule.getConsecutiveDays());
        response.setEnabled(rule.getEnabled());
        response.setCreateTime(rule.getCreateTime());
        response.setUpdateTime(rule.getUpdateTime());
        return response;
    }

    private StrategyWarningResponse toResponse(StrategyWarning warning) {
        StrategyWarningResponse response = new StrategyWarningResponse();
        response.setWarningId(warning.getId());
        response.setWarningNo(warning.getWarningNo());
        response.setStrategyId(warning.getStrategyId());
        Strategy strategy = strategyMapper.selectById(warning.getStrategyId());
        response.setStrategyName(strategy == null ? null : strategy.getStrategyName());
        response.setMonitorRuleId(warning.getMonitorRuleId());
        response.setWarningType(warning.getWarningType());
        response.setWarningLevel(warning.getWarningLevel());
        response.setWarningTitle(defaultText(warning.getWarningTitle(), titleOf(warning.getWarningType())));
        response.setWarningContent(defaultText(warning.getWarningContent(), warning.getWarningMessage()));
        response.setWarningMessage(defaultText(warning.getWarningMessage(), response.getWarningContent()));
        response.setMetricValue(warning.getMetricValue());
        response.setThresholdValue(warning.getThresholdValue());
        response.setWarningStatus(statusOf(warning));
        response.setStatus(statusOf(warning));
        response.setTriggerTime(timeOf(warning));
        response.setWarningTime(warning.getWarningTime());
        response.setHandledAt(warning.getHandledAt());
        response.setHandledBy(warning.getHandledBy());
        response.setHandlerName(warning.getHandlerName());
        response.setHandleOpinion(warning.getHandleOpinion());
        response.setHandleLogs(strategyWarningHandleLogMapper.selectList(new LambdaQueryWrapper<StrategyWarningHandleLog>()
                        .eq(StrategyWarningHandleLog::getWarningId, warning.getId())
                        .orderByAsc(StrategyWarningHandleLog::getCreateTime)
                        .orderByAsc(StrategyWarningHandleLog::getId))
                .stream().map(this::toLogResponse).toList());
        return response;
    }

    private StrategyWarningResponse.HandleLog toLogResponse(StrategyWarningHandleLog log) {
        StrategyWarningResponse.HandleLog response = new StrategyWarningResponse.HandleLog();
        response.setLogId(log.getId());
        response.setWarningId(log.getWarningId());
        response.setBeforeStatus(log.getBeforeStatus());
        response.setAfterStatus(log.getAfterStatus());
        response.setOperation(log.getOperation());
        response.setOpinion(log.getOpinion());
        response.setOperatorName(log.getOperatorName());
        response.setCreateTime(log.getCreateTime());
        return response;
    }

    private StrategyMonitorSummaryResponse.StrategyItem toStrategyMonitorItem(Strategy strategy) {
        StrategyMonitorSummaryResponse.StrategyItem item = new StrategyMonitorSummaryResponse.StrategyItem();
        item.setStrategyId(strategy.getId());
        item.setStrategyCode(strategy.getStrategyCode());
        item.setStrategyName(strategy.getStrategyName());
        var live=StrategyDaily.metrics(monitorDb,strategy.getId());
        item.setAnnualReturn(live.annual());
        item.setMaxDrawdown(live.drawdown());
        item.setVolatility(live.volatility());
        try {
            item.setMaxDeviation(strategyRebalanceService.getWeightDeviation(strategy.getId()).getMaxDeviation());
        } catch (RuntimeException ex) {
            item.setMaxDeviation(BigDecimal.ZERO);
        }
        item.setOpenWarningCount(strategyWarningMapper.selectCount(new LambdaQueryWrapper<StrategyWarning>()
                .eq(StrategyWarning::getStrategyId, strategy.getId())
                .in(StrategyWarning::getWarningStatus, ACTIVE_WARNING_STATUSES)));
        item.setRiskStatus(item.getOpenWarningCount() > 0 ? "ATTENTION" : "NORMAL");
        return item;
    }

    private List<StrategyMonitorSummaryResponse.TrendItem> toStrategyMetricTrend(Long strategyId) {
        return monitorDb.query("""
            SELECT d,v FROM (SELECT performance_date d,cumulative_return v FROM strategy_performance
            WHERE strategy_id=? AND cumulative_return IS NOT NULL ORDER BY performance_date DESC LIMIT 252) windowed ORDER BY d
            """,(r,n)->trendItem(r.getObject(1,LocalDate.class),"累计收益",r.getBigDecimal(2)),strategyId);
    }

    private List<StrategyMonitorSummaryResponse.TrendItem> toWarningTrendItems(List<StrategyWarning> warnings) {
        LocalDate start = LocalDate.now().minusDays(9);
        Map<LocalDate, Long> grouped = warnings.stream()
                .filter(item -> timeOf(item) != null && !timeOf(item).toLocalDate().isBefore(start))
                .collect(Collectors.groupingBy(item -> timeOf(item).toLocalDate(), LinkedHashMap::new, Collectors.counting()));
        List<StrategyMonitorSummaryResponse.TrendItem> items = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            LocalDate date = start.plusDays(i);
            items.add(trendItem(date, "预警数量", BigDecimal.valueOf(grouped.getOrDefault(date, 0L))));
        }
        return items;
    }

    private List<StrategyMonitorSummaryResponse.TrendItem> toMetricTrend(String name, String warningType) {
        List<StrategyWarning> warnings = strategyWarningMapper.selectList(new LambdaQueryWrapper<StrategyWarning>()
                .eq(StrategyWarning::getWarningType, warningType)
                .orderByDesc(StrategyWarning::getTriggerTime)
                .last("LIMIT 10"));
        return warnings.stream()
                .sorted(Comparator.comparing(this::timeOf))
                .map(item -> trendItem(timeOf(item).toLocalDate(), name, valueOr(item.getMetricValue(), BigDecimal.ZERO)))
                .toList();
    }

    private StrategyMonitorSummaryResponse.TrendItem trendItem(LocalDate date, String name, BigDecimal value) {
        StrategyMonitorSummaryResponse.TrendItem item = new StrategyMonitorSummaryResponse.TrendItem();
        item.setDate(date);
        item.setName(name);
        item.setValue(value == null ? BigDecimal.ZERO : value.setScale(6, RoundingMode.HALF_UP));
        return item;
    }

    private List<StrategyMonitorSummaryResponse.DistributionItem> toDistribution(List<StrategyWarning> warnings, Function<StrategyWarning, String> classifier) {
        return warnings.stream()
                .collect(Collectors.groupingBy(item -> defaultText(classifier.apply(item), "UNKNOWN"), LinkedHashMap::new, Collectors.counting()))
                .entrySet().stream()
                .map(entry -> {
                    StrategyMonitorSummaryResponse.DistributionItem item = new StrategyMonitorSummaryResponse.DistributionItem();
                    item.setCode(entry.getKey());
                    item.setName(entry.getKey());
                    item.setValue(entry.getValue());
                    return item;
                })
                .toList();
    }

    private List<StrategyMonitorSummaryResponse.DistributionItem> toRiskDistribution(long normal, long warning) {
        StrategyMonitorSummaryResponse.DistributionItem normalItem = new StrategyMonitorSummaryResponse.DistributionItem();
        normalItem.setCode("NORMAL");
        normalItem.setName("正常");
        normalItem.setValue(normal);
        StrategyMonitorSummaryResponse.DistributionItem warningItem = new StrategyMonitorSummaryResponse.DistributionItem();
        warningItem.setCode("ATTENTION");
        warningItem.setName("预警");
        warningItem.setValue(warning);
        return List.of(normalItem, warningItem);
    }

    private void addWarningDistribution(List<StrategyWarningDistributionResponse> responses, String dimension, List<StrategyWarning> warnings, Function<StrategyWarning, String> classifier) {
        warnings.stream()
                .collect(Collectors.groupingBy(item -> defaultText(classifier.apply(item), "UNKNOWN"), LinkedHashMap::new, Collectors.counting()))
                .forEach((code, count) -> {
                    StrategyWarningDistributionResponse response = new StrategyWarningDistributionResponse();
                    response.setDimension(dimension);
                    response.setCode(code);
                    response.setName(code);
                    response.setCount(count);
                    responses.add(response);
                });
    }

    private BigDecimal maxGrouped(StrategyWeightDeviationResponse deviation, Function<com.example.advisor.strategy.dto.StrategyHoldingCurrentResponse.HoldingItem, String> classifier) {
        return deviation.getFundDeviations().stream()
                .collect(Collectors.groupingBy(item -> defaultText(classifier.apply(item), "未分类"), Collectors.mapping(item -> valueOr(item.getCurrentWeight(), BigDecimal.ZERO), Collectors.reducing(BigDecimal.ZERO, BigDecimal::add))))
                .values().stream()
                .max(BigDecimal::compareTo)
                .orElse(BigDecimal.ZERO);
    }

    private StrategyBacktest latestBacktest(Long strategyId) {
        return strategyBacktestMapper.selectOne(new LambdaQueryWrapper<StrategyBacktest>()
                .eq(StrategyBacktest::getStrategyId, strategyId)
                .eq(StrategyBacktest::getStatus, "SUCCESS")
                .orderByDesc(StrategyBacktest::getFinishedAt)
                .orderByDesc(StrategyBacktest::getId)
                .last("LIMIT 1"));
    }

    private Strategy requireStrategy(Long strategyId) {
        Strategy strategy = strategyMapper.selectById(strategyId);
        if (strategy == null) {
            throw new BusinessException(404, "strategy does not exist");
        }
        return strategy;
    }

    private StrategyWarning requireWarning(Long id) {
        StrategyWarning warning = strategyWarningMapper.selectById(id);
        if (warning == null) {
            throw new BusinessException(404, "strategy warning does not exist");
        }
        return warning;
    }

    private String titleOf(String warningType) {
        return switch (normalizeNullable(warningType)) {
            case "RETURN_DROP" -> "策略收益下降";
            case "DRAWDOWN_LIMIT" -> "最大回撤超过阈值";
            case "VOLATILITY_LIMIT" -> "波动率超过阈值";
            case "FUND_CONCENTRATION" -> "单只基金集中度超限";
            case "COMPANY_CONCENTRATION" -> "基金公司集中度超限";
            case "INDUSTRY_CONCENTRATION" -> "行业集中度超限";
            case "ASSET_DEVIATION" -> "资产配置偏离";
            case "CASH_SHORTAGE" -> "现金比例不足";
            case "RISK_LEVEL_CHANGE" -> "基金风险等级变化";
            case "NAV_MISSING" -> "净值数据缺失";
            case "REBALANCE_REQUIRED" -> "建议执行再平衡";
            default -> "策略风险预警";
        };
    }

    private String contentOf(String warningType) {
        return switch (normalizeNullable(warningType)) {
            case "RETURN_DROP" -> "策略近期收益表现低于监控阈值，需要复核组合收益来源。";
            case "DRAWDOWN_LIMIT" -> "策略最大回撤超过预警阈值，需要关注风险暴露。";
            case "VOLATILITY_LIMIT" -> "策略波动率超过阈值，建议检查高波动持仓。";
            case "FUND_CONCENTRATION" -> "单只基金权重超过集中度上限，建议分散持仓。";
            case "COMPANY_CONCENTRATION" -> "基金公司集中度超过上限，需要降低管理人集中风险。";
            case "INDUSTRY_CONCENTRATION" -> "行业集中度超过规则上限，建议优化资产分散度。";
            case "ASSET_DEVIATION" -> "资产类别配置偏离目标区间，建议执行再平衡检查。";
            case "CASH_SHORTAGE" -> "现金比例低于最低流动性要求，需要补足现金垫。";
            case "RISK_LEVEL_CHANGE" -> "成分基金风险等级变化，需要复核策略适配性。";
            case "NAV_MISSING" -> "基金净值数据存在缺失，可能影响当日监控计算。";
            case "REBALANCE_REQUIRED" -> "监控规则建议生成策略再平衡方案。";
            default -> "策略运行指标触发监控规则，请及时处理。";
        };
    }

    private String statusOf(StrategyWarning warning) {
        return StringUtils.hasText(warning.getWarningStatus()) ? warning.getWarningStatus() : defaultText(warning.getStatus(), "OPEN");
    }

    private LocalDateTime timeOf(StrategyWarning warning) {
        return warning.getTriggerTime() == null ? warning.getWarningTime() : warning.getTriggerTime();
    }

    private String normalizeNullable(String value) {
        return StringUtils.hasText(value) ? value.trim().toUpperCase(Locale.ROOT) : "";
    }

    private String normalizeRequired(String value, String fieldName) {
        if (!StringUtils.hasText(value)) {
            throw new BusinessException(400, fieldName + " cannot be blank");
        }
        return value.trim().toUpperCase(Locale.ROOT);
    }

    private String defaultText(String value, String fallback) {
        return StringUtils.hasText(value) ? value.trim() : fallback;
    }

    private BigDecimal valueOr(BigDecimal value, BigDecimal fallback) {
        return value == null ? fallback : value;
    }

    private BigDecimal abs(BigDecimal value) {
        return value == null ? null : value.abs();
    }

    private String generateWarningNo(Long strategyId) {
        return "SW" + LocalDateTime.now().format(WARNING_NO_FORMAT)
                + String.format("%03d%05d", strategyId % 1000, Math.abs(System.nanoTime() % 100000));
    }
}
