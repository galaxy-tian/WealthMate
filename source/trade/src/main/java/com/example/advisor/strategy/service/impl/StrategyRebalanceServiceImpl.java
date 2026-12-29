package com.example.advisor.strategy.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.fund.entity.Fund;
import com.example.advisor.fund.entity.FundCompany;
import com.example.advisor.fund.mapper.FundCompanyMapper;
import com.example.advisor.fund.mapper.FundMapper;
import com.example.advisor.portfolio.entity.PortfolioHolding;
import com.example.advisor.portfolio.entity.PortfolioProduct;
import com.example.advisor.portfolio.mapper.PortfolioHoldingMapper;
import com.example.advisor.portfolio.mapper.PortfolioProductMapper;
import com.example.advisor.strategy.dto.StrategyHoldingCurrentResponse;
import com.example.advisor.strategy.dto.StrategyRebalanceCheckRequest;
import com.example.advisor.strategy.dto.StrategyRebalanceCheckResponse;
import com.example.advisor.strategy.dto.StrategyRebalanceRecordCreateRequest;
import com.example.advisor.strategy.dto.StrategyRebalanceRecordResponse;
import com.example.advisor.strategy.dto.StrategyRebalanceRuleRequest;
import com.example.advisor.strategy.dto.StrategyRebalanceRuleResponse;
import com.example.advisor.strategy.dto.StrategyRebalanceRuleStatusRequest;
import com.example.advisor.strategy.dto.StrategyRebalanceSuggestionRequest;
import com.example.advisor.strategy.dto.StrategyRebalanceSuggestionResponse;
import com.example.advisor.strategy.dto.StrategyRebalanceTaskCreateRequest;
import com.example.advisor.strategy.dto.StrategyWeightDeviationResponse;
import com.example.advisor.strategy.entity.Strategy;
import com.example.advisor.strategy.entity.StrategyAssetAllocation;
import com.example.advisor.strategy.entity.StrategyBacktest;
import com.example.advisor.strategy.entity.StrategyBacktestHolding;
import com.example.advisor.strategy.entity.StrategyHolding;
import com.example.advisor.strategy.entity.StrategyHoldingSnapshot;
import com.example.advisor.strategy.entity.StrategyRebalanceCheck;
import com.example.advisor.strategy.entity.StrategyRebalanceRecord;
import com.example.advisor.strategy.entity.StrategyRebalanceRule;
import com.example.advisor.strategy.mapper.StrategyAssetAllocationMapper;
import com.example.advisor.strategy.mapper.StrategyBacktestHoldingMapper;
import com.example.advisor.strategy.mapper.StrategyBacktestMapper;
import com.example.advisor.strategy.mapper.StrategyHoldingMapper;
import com.example.advisor.strategy.mapper.StrategyHoldingSnapshotMapper;
import com.example.advisor.strategy.mapper.StrategyMapper;
import com.example.advisor.strategy.mapper.StrategyRebalanceCheckMapper;
import com.example.advisor.strategy.mapper.StrategyRebalanceRecordMapper;
import com.example.advisor.strategy.mapper.StrategyRebalanceRuleMapper;
import com.example.advisor.strategy.service.StrategyRebalanceService;
import com.example.advisor.trade.dto.RebalanceTaskDetailItemResponse;
import com.example.advisor.trade.dto.RebalanceTaskDetailResponse;
import com.example.advisor.trade.entity.RebalanceComparisonSnapshot;
import com.example.advisor.trade.entity.RebalanceTask;
import com.example.advisor.trade.entity.RebalanceTaskDetail;
import com.example.advisor.trade.entity.AccountPosition;
import com.example.advisor.trade.entity.WealthAccount;
import com.example.advisor.trade.mapper.RebalanceComparisonSnapshotMapper;
import com.example.advisor.trade.mapper.RebalanceTaskDetailMapper;
import com.example.advisor.trade.mapper.RebalanceTaskMapper;
import com.example.advisor.trade.mapper.WealthAccountMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class StrategyRebalanceServiceImpl implements StrategyRebalanceService {

    private static final Set<String> CYCLES = Set.of("WEEKLY", "MONTHLY", "QUARTERLY", "SEMI_ANNUAL", "ANNUAL");
    private static final Set<String> MODES = Set.of("MANUAL", "PERIODIC", "THRESHOLD", "HYBRID");
    private static final Set<String> RULE_STATUSES = Set.of("ACTIVE", "INACTIVE");
    private static final BigDecimal DEFAULT_DEVIATION_THRESHOLD = new BigDecimal("0.050000");
    private static final BigDecimal DEFAULT_ASSET_THRESHOLD = new BigDecimal("0.080000");
    private static final BigDecimal DEFAULT_MIN_TRADE_AMOUNT = new BigDecimal("5000.00");
    private static final BigDecimal DEFAULT_MIN_TRADE_RATIO = new BigDecimal("0.003000");
    private static final BigDecimal DEFAULT_SINGLE_FUND_LIMIT = new BigDecimal("0.350000");
    private static final BigDecimal DEFAULT_COMPANY_LIMIT = new BigDecimal("0.450000");
    private static final BigDecimal DEFAULT_INDUSTRY_LIMIT = new BigDecimal("0.600000");
    private static final BigDecimal DEFAULT_CASH_RATIO = new BigDecimal("0.030000");
    private static final BigDecimal FEE_RATE = new BigDecimal("0.001000");
    private static final DateTimeFormatter TASK_NO_FORMAT = DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS");

    private final StrategyMapper strategyMapper;
    private final StrategyHoldingMapper strategyHoldingMapper;
    private final StrategyAssetAllocationMapper strategyAssetAllocationMapper;
    private final StrategyHoldingSnapshotMapper strategyHoldingSnapshotMapper;
    private final StrategyBacktestMapper strategyBacktestMapper;
    private final StrategyBacktestHoldingMapper strategyBacktestHoldingMapper;
    private final StrategyRebalanceRuleMapper strategyRebalanceRuleMapper;
    private final StrategyRebalanceRecordMapper strategyRebalanceRecordMapper;
    private final StrategyRebalanceCheckMapper strategyRebalanceCheckMapper;
    private final FundMapper fundMapper;
    private final FundCompanyMapper fundCompanyMapper;
    private final PortfolioProductMapper portfolioProductMapper;
    private final PortfolioHoldingMapper portfolioHoldingMapper;
    private final WealthAccountMapper wealthAccountMapper;
    private final RebalanceTaskMapper rebalanceTaskMapper;
    private final RebalanceTaskDetailMapper rebalanceTaskDetailMapper;
    private final RebalanceComparisonSnapshotMapper rebalanceComparisonSnapshotMapper;

    @Override
    public StrategyRebalanceRuleResponse getRule(Long strategyId) {
        requireStrategy(strategyId);
        StrategyRebalanceRule rule = latestRule(strategyId);
        return rule == null ? null : toRuleResponse(rule);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createRule(Long strategyId, StrategyRebalanceRuleRequest request) {
        assertStrategyMutable(strategyId);
        validateRuleRequest(request);
        StrategyRebalanceRule existing = strategyRebalanceRuleMapper.selectOne(new LambdaQueryWrapper<StrategyRebalanceRule>()
                .eq(StrategyRebalanceRule::getStrategyId, strategyId)
                .eq(StrategyRebalanceRule::getStatus, "ACTIVE")
                .last("LIMIT 1"));
        if (existing != null) {
            throw new BusinessException(400, "active rebalance rule already exists");
        }

        StrategyRebalanceRule rule = new StrategyRebalanceRule();
        fillRule(rule, strategyId, request);
        int insertCount = strategyRebalanceRuleMapper.insert(rule);
        if (insertCount != 1 || rule.getId() == null) {
            throw new BusinessException(500, "rebalance rule create failed");
        }
        return rule.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateRule(Long strategyId, StrategyRebalanceRuleRequest request) {
        assertStrategyMutable(strategyId);
        validateRuleRequest(request);
        StrategyRebalanceRule rule = latestRule(strategyId);
        if (rule == null) {
            rule = new StrategyRebalanceRule();
            fillRule(rule, strategyId, request);
            strategyRebalanceRuleMapper.insert(rule);
            return;
        }
        fillRule(rule, strategyId, request);
        int updateCount = strategyRebalanceRuleMapper.updateById(rule);
        if (updateCount != 1) {
            throw new BusinessException(500, "rebalance rule update failed");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateRuleStatus(Long strategyId, StrategyRebalanceRuleStatusRequest request) {
        assertStrategyMutable(strategyId);
        StrategyRebalanceRule rule = latestRule(strategyId);
        if (rule == null) {
            throw new BusinessException(404, "rebalance rule does not exist");
        }
        String status = normalizeRuleStatus(request.getStatus());
        rule.setStatus(status);
        rule.setEnabled("ACTIVE".equals(status));
        int updateCount = strategyRebalanceRuleMapper.updateById(rule);
        if (updateCount != 1) {
            throw new BusinessException(500, "rebalance rule status update failed");
        }
    }

    @Override
    public StrategyHoldingCurrentResponse getCurrentHoldings(Long strategyId) {
        Strategy strategy = requireStrategy(strategyId);
        List<StrategyHolding> targets = loadTargetHoldings(strategyId);
        if (targets.isEmpty()) {
            var missing=new StrategyHoldingCurrentResponse();
            missing.setStrategyId(strategyId);
            missing.setSourceType("UNAVAILABLE");
            missing.setSourceLabel("策略未配置成分");
            return missing;
        }
        return buildCurrentHoldings(strategy, targets, null, null);
    }

    @Override
    public StrategyWeightDeviationResponse getWeightDeviation(Long strategyId) {
        StrategyHoldingCurrentResponse current = getCurrentHoldings(strategyId);
        StrategyRebalanceRule rule = defaultRuleIfAbsent(strategyId);
        if("UNAVAILABLE".equals(current.getSourceType())) {
            var unavailable=new StrategyWeightDeviationResponse();
            unavailable.setStrategyId(strategyId);
            unavailable.setRiskStatus("UNAVAILABLE");
            unavailable.setTriggerReasons(List.of(current.getSourceLabel()));
            return unavailable;
        }
        List<String> reasons = evaluateTriggerReasons(current, rule, false);

        StrategyWeightDeviationResponse response = new StrategyWeightDeviationResponse();
        response.setStrategyId(strategyId);
        response.setTotalAsset(current.getTotalAsset());
        response.setCashRatio(current.getCashRatio());
        response.setFundDeviations(current.getHoldings());
        response.setAssetDeviations(current.getAssetAllocations());
        response.setMaxDeviation(maxAbs(current.getHoldings(), StrategyHoldingCurrentResponse.HoldingItem::getDeviation));
        response.setMaxAssetDeviation(maxAbs(current.getAssetAllocations(), StrategyHoldingCurrentResponse.AssetItem::getDeviation));
        response.setTriggerReasons(reasons);
        response.setRiskStatus(reasons.isEmpty() ? "NORMAL" : "ATTENTION");
        return response;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public StrategyRebalanceCheckResponse checkRebalance(Long strategyId, StrategyRebalanceCheckRequest request) {
        StrategyHoldingCurrentResponse current = getCurrentHoldings(strategyId);
        StrategyRebalanceRule rule = defaultRuleIfAbsent(strategyId);
        if("UNAVAILABLE".equals(current.getSourceType()))throw new BusinessException(409,current.getSourceLabel());
        boolean manual = request != null && Boolean.TRUE.equals(request.getManual());
        List<String> reasons = evaluateTriggerReasons(current, rule, manual);
        boolean triggered = !reasons.isEmpty();

        StrategyRebalanceCheck check = new StrategyRebalanceCheck();
        check.setStrategyId(strategyId);
        check.setRuleId(rule.getId());
        check.setCheckTime(LocalDateTime.now());
        check.setTriggerStatus(triggered ? "TRIGGERED" : "NOT_TRIGGERED");
        check.setMaxDeviation(maxAbs(current.getHoldings(), StrategyHoldingCurrentResponse.HoldingItem::getDeviation));
        check.setTriggerReason(String.join("；", reasons));
        check.setTotalAsset(current.getTotalAsset());
        check.setCurrentCashRatio(current.getCashRatio());
        strategyRebalanceCheckMapper.insert(check);

        if (rule.getId() != null) {
            rule.setLastCheckTime(check.getCheckTime());
            strategyRebalanceRuleMapper.updateById(rule);
        }

        StrategyRebalanceCheckResponse response = new StrategyRebalanceCheckResponse();
        response.setCheckId(check.getId());
        response.setStrategyId(strategyId);
        response.setRuleId(rule.getId());
        response.setTriggered(triggered);
        response.setTriggerStatus(check.getTriggerStatus());
        response.setTriggerType(manual ? "MANUAL" : defaultText(rule.getRebalanceMode(), "THRESHOLD"));
        response.setTriggerReasons(reasons);
        response.setMaxDeviation(check.getMaxDeviation());
        response.setTotalAsset(current.getTotalAsset());
        response.setCurrentCashRatio(current.getCashRatio());
        response.setSuggestedAction(triggered ? "建议生成再平衡方案" : "保持观察");
        response.setCheckTime(check.getCheckTime());
        response.setFundDeviations(current.getHoldings());
        response.setAssetDeviations(current.getAssetAllocations());
        response.setConcentrationRisks(reasons.stream()
                .filter(item -> item.contains("集中度") || item.contains("单只基金"))
                .toList());
        return response;
    }

    @Override
    public StrategyRebalanceSuggestionResponse generateSuggestion(Long strategyId, StrategyRebalanceSuggestionRequest request) {
        return buildSuggestion(strategyId, request);
    }

    @Override
    public StrategyRebalanceSuggestionResponse simulateRebalance(Long strategyId, StrategyRebalanceSuggestionRequest request) {
        StrategyRebalanceSuggestionResponse response = buildSuggestion(strategyId, request);
        if(!"UNAVAILABLE".equals(response.getSourceType()))response.getValidations().addAll(validateAfterRebalance(response));
        return response;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RebalanceTaskDetailResponse createTask(Long strategyId, StrategyRebalanceTaskCreateRequest request) {
        Strategy strategy = requireStrategy(strategyId);
        StrategyRebalanceRule rule = defaultRuleIfAbsent(strategyId);
        if(request!=null && (request.getTotalAsset()!=null || request.getAvailableCash()!=null))
            throw new BusinessException(409,"试算资金不可用于实际任务，请刷新账户持仓");
        StrategyRebalanceSuggestionResponse suggestion = simulateRebalance(strategyId, new StrategyRebalanceSuggestionRequest());
        if(!"REAL_PRODUCT".equals(suggestion.getSourceType()))throw new BusinessException(409,"无真实账户持仓，无法生成任务");
        if(suggestion.getEstimatedBuyAmount().signum()==0 && suggestion.getEstimatedSellAmount().signum()==0)
            throw new BusinessException(409,"本次无达到执行条件的实际调整，未创建任务");

        RebalanceTask task = new RebalanceTask();
        task.setTaskNo(generateTaskNo(strategyId));
        task.setTaskName(strategy.getStrategyName() + "再平衡任务");
        task.setProductId(firstListedProduct(strategyId) == null ? null : firstListedProduct(strategyId).getId());
        task.setStrategyId(strategyId);
        task.setRuleId(rule.getId());
        task.setSourceType(normalizeOptional(request == null ? null : request.getSourceType(), defaultText(rule.getRebalanceMode(), "THRESHOLD")));
        task.setTaskStatus("PENDING");
        task.setStatus("PENDING");
        task.setTriggerReason(StringUtils.hasText(request == null ? null : request.getTriggerReason())
                ? request.getTriggerReason().trim()
                : String.join("；", getWeightDeviation(strategyId).getTriggerReasons()));
        task.setTotalAsset(suggestion.getTotalAsset());
        task.setEstimatedBuyAmount(suggestion.getEstimatedBuyAmount());
        task.setEstimatedSellAmount(suggestion.getEstimatedSellAmount());
        task.setEstimatedFee(suggestion.getEstimatedFee());
        var actor = com.example.advisor.auth.service.impl.WorkspaceAccess.requireOperator();
        task.setCreatedBy(actor.id());
        task.setOperatorName(actor.name());
        int insertCount = rebalanceTaskMapper.insert(task);
        if (insertCount != 1 || task.getId() == null) {
            throw new BusinessException(500, "rebalance task create failed");
        }

        List<RebalanceTaskDetailItemResponse> details = new ArrayList<>();
        for (StrategyRebalanceSuggestionResponse.TradeSuggestion trade : suggestion.getTrades()) {
            RebalanceTaskDetail detail = new RebalanceTaskDetail();
            detail.setTaskId(task.getId());
            detail.setFundId(trade.getFundId());
            detail.setCurrentWeight(trade.getCurrentWeight());
            detail.setTargetWeight(trade.getTargetWeight());
            detail.setWeightDeviation(trade.getWeightDeviation());
            detail.setCurrentMarketValue(trade.getCurrentMarketValue());
            detail.setTargetMarketValue(trade.getTargetMarketValue());
            detail.setAdjustmentDirection(trade.getDirection());
            detail.setAdjustmentAmount(trade.getAdjustmentAmount());
            detail.setEstimatedShare(trade.getEstimatedShare());
            detail.setReason(trade.getReason());
            detail.setOldWeight(trade.getCurrentWeight());
            detail.setNewWeight(trade.getTargetWeight());
            detail.setDiffWeight(trade.getTargetWeight().subtract(trade.getCurrentWeight()).setScale(6, RoundingMode.HALF_UP));
            detail.setTradeDirection(trade.getDirection());
            detail.setEstimateAmount(trade.getAdjustmentAmount());
            rebalanceTaskDetailMapper.insert(detail);
            details.add(toDetailResponse(detail, trade.getFundCode(), trade.getFundName()));
        }

        List<RebalanceTaskDetailResponse.ComparisonItem> comparisons = new ArrayList<>();
        for (StrategyRebalanceSuggestionResponse.ComparisonItem item : suggestion.getComparisons()) {
            RebalanceComparisonSnapshot snapshot = new RebalanceComparisonSnapshot();
            snapshot.setTaskId(task.getId());
            snapshot.setFundId(item.getFundId());
            snapshot.setBeforeWeight(item.getBeforeWeight());
            snapshot.setAfterWeight(item.getAfterWeight());
            snapshot.setTargetWeight(item.getTargetWeight());
            snapshot.setBeforeMarketValue(item.getBeforeMarketValue());
            snapshot.setAfterMarketValue(item.getAfterMarketValue());
            rebalanceComparisonSnapshotMapper.insert(snapshot);

            RebalanceTaskDetailResponse.ComparisonItem comparison = new RebalanceTaskDetailResponse.ComparisonItem();
            comparison.setFundId(item.getFundId());
            comparison.setFundCode(item.getFundCode());
            comparison.setFundName(item.getFundName());
            comparison.setBeforeWeight(item.getBeforeWeight());
            comparison.setAfterWeight(item.getAfterWeight());
            comparison.setTargetWeight(item.getTargetWeight());
            comparison.setBeforeMarketValue(item.getBeforeMarketValue());
            comparison.setAfterMarketValue(item.getAfterMarketValue());
            comparisons.add(comparison);
        }

        RebalanceTaskDetailResponse response = new RebalanceTaskDetailResponse();
        response.setTaskId(task.getId());
        response.setTaskNo(task.getTaskNo());
        response.setTaskName(task.getTaskName());
        response.setProductId(task.getProductId());
        response.setStrategyId(strategyId);
        response.setStrategyCode(strategy.getStrategyCode());
        response.setStrategyName(strategy.getStrategyName());
        response.setRuleId(rule.getId());
        response.setSourceType(task.getSourceType());
        response.setTaskStatus(task.getTaskStatus());
        response.setTriggerReason(task.getTriggerReason());
        response.setStatus(task.getStatus());
        response.setTotalAsset(task.getTotalAsset());
        response.setEstimatedBuyAmount(task.getEstimatedBuyAmount());
        response.setEstimatedSellAmount(task.getEstimatedSellAmount());
        response.setEstimatedFee(task.getEstimatedFee());
        response.setOperatorName(task.getOperatorName());
        response.setDetails(details);
        response.setComparisons(comparisons);
        response.setCreatedAt(task.getCreatedAt());
        return response;
    }

    @Override
    public PageResult<StrategyRebalanceRecordResponse> listRecords(Long strategyId, Integer pageNo, Integer pageSize) {
        requireStrategy(strategyId);
        Page<StrategyRebalanceRecord> page = new Page<>(pageNo == null ? 1 : pageNo, pageSize == null ? 10 : pageSize);
        Page<StrategyRebalanceRecord> resultPage = strategyRebalanceRecordMapper.selectPage(page,
                new LambdaQueryWrapper<StrategyRebalanceRecord>()
                        .eq(StrategyRebalanceRecord::getStrategyId, strategyId)
                        .orderByDesc(StrategyRebalanceRecord::getCreatedAt)
                        .orderByDesc(StrategyRebalanceRecord::getId));
        return PageResult.<StrategyRebalanceRecordResponse>builder()
                .records(resultPage.getRecords().stream().map(this::toRecordResponse).toList())
                .total(resultPage.getTotal())
                .pageNo(resultPage.getCurrent())
                .pageSize(resultPage.getSize())
                .build();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createRecord(Long strategyId, StrategyRebalanceRecordCreateRequest request) {
        requireStrategy(strategyId);
        StrategyRebalanceRecord record = new StrategyRebalanceRecord();
        record.setStrategyId(strategyId);
        record.setBeforeSnapshot(request.getBeforeSnapshot());
        record.setAfterSnapshot(request.getAfterSnapshot());
        record.setReason(request.getReason());
        record.setStatus(StringUtils.hasText(request.getStatus()) ? request.getStatus().trim().toUpperCase(Locale.ROOT) : "COMPLETED");
        record.setCreatedBy(com.example.advisor.auth.service.impl.WorkspaceAccess.requireOperator().id());
        int insertCount = strategyRebalanceRecordMapper.insert(record);
        if (insertCount != 1 || record.getId() == null) {
            throw new BusinessException(500, "rebalance record create failed");
        }
        return record.getId();
    }

    @Override
    public StrategyRebalanceRecordResponse getRecord(Long recordId) {
        StrategyRebalanceRecord record = strategyRebalanceRecordMapper.selectById(recordId);
        if (record == null) {
            throw new BusinessException(404, "rebalance record does not exist");
        }
        return toRecordResponse(record);
    }

    private StrategyRebalanceSuggestionResponse buildSuggestion(Long strategyId, StrategyRebalanceSuggestionRequest request) {
        Strategy strategy = requireStrategy(strategyId);
        List<StrategyHolding> targets = loadTargetHoldings(strategyId);
        BigDecimal totalOverride = request == null ? null : request.getTotalAsset();
        BigDecimal cashOverride = request == null ? null : request.getAvailableCash();
        if(targets.isEmpty()){
            var missing=new StrategyRebalanceSuggestionResponse();
            missing.setStrategyId(strategyId);
            missing.setSourceType("UNAVAILABLE");
            missing.setSourceLabel("策略未配置成分");
            return missing;
        }
        if((totalOverride!=null && totalOverride.signum()<=0)||(cashOverride!=null && cashOverride.signum()<0))
            throw new BusinessException(400,"试算金额无效");
        StrategyHoldingCurrentResponse current = buildCurrentHoldings(strategy, targets, totalOverride, cashOverride);
        if("UNAVAILABLE".equals(current.getSourceType())){
            var empty=new StrategyRebalanceSuggestionResponse();
            empty.setStrategyId(strategyId);
            empty.setSourceType("UNAVAILABLE");
            empty.setSourceLabel(current.getSourceLabel());
            empty.setMessages(List.of(current.getSourceLabel()));
            return empty;
        }
        if(current.getCashAmount().compareTo(current.getTotalAsset())>0)throw new BusinessException(400,"现金超过总资产");
        StrategyRebalanceRule rule = defaultRuleIfAbsent(strategyId);

        BigDecimal totalAsset = positiveOrDefault(totalOverride, current.getTotalAsset());
        BigDecimal availableCash = positiveOrDefault(cashOverride, current.getCashAmount());
        BigDecimal minAmount = positiveOrDefault(request == null ? null : request.getMinTradeAmount(), valueOr(rule.getMinTradeAmount(), DEFAULT_MIN_TRADE_AMOUNT));
        BigDecimal minRatio = positiveOrDefault(request == null ? null : request.getMinTradeRatio(), valueOr(rule.getMinTradeRatio(), DEFAULT_MIN_TRADE_RATIO));
        BigDecimal threshold = positiveOrDefault(request == null ? null : request.getDeviationThreshold(), valueOr(rule.getDeviationThreshold(), DEFAULT_DEVIATION_THRESHOLD));

        List<StrategyRebalanceSuggestionResponse.TradeSuggestion> trades = new ArrayList<>();
        BigDecimal sellTotal = BigDecimal.ZERO;
        BigDecimal buyTotal = BigDecimal.ZERO;
        for (StrategyHoldingCurrentResponse.HoldingItem holding : current.getHoldings()) {
            BigDecimal targetMarket = totalAsset.multiply(valueOr(holding.getTargetWeight(), BigDecimal.ZERO)).setScale(2, RoundingMode.HALF_UP);
            BigDecimal currentMarket = totalAsset.multiply(valueOr(holding.getCurrentWeight(), BigDecimal.ZERO)).setScale(2, RoundingMode.HALF_UP);
            BigDecimal adjustment = targetMarket.subtract(currentMarket).setScale(2, RoundingMode.HALF_UP);
            BigDecimal ratio = totalAsset.compareTo(BigDecimal.ZERO) == 0
                    ? BigDecimal.ZERO
                    : adjustment.abs().divide(totalAsset, 6, RoundingMode.HALF_UP);
            boolean belowThreshold = valueOr(holding.getAbsDeviation(), BigDecimal.ZERO).compareTo(threshold) < 0;
            boolean tooSmall = adjustment.abs().compareTo(minAmount) < 0 || ratio.compareTo(minRatio) < 0;
            String direction = "HOLD";
            String reason = "偏离较小，保持观察";
            BigDecimal executableAmount = BigDecimal.ZERO;
            if (!belowThreshold && !tooSmall && adjustment.compareTo(BigDecimal.ZERO) > 0) {
                direction = "BUY";
                reason = "低配基金补足至目标权重";
                executableAmount = adjustment.abs();
                buyTotal = buyTotal.add(executableAmount);
            } else if (!belowThreshold && !tooSmall && adjustment.compareTo(BigDecimal.ZERO) < 0) {
                direction = "SELL";
                reason = "高配基金降低至目标权重";
                executableAmount = adjustment.abs();
                sellTotal = sellTotal.add(executableAmount);
            } else if (tooSmall) {
                reason = "低于最小调整要求";
            }

            StrategyRebalanceSuggestionResponse.TradeSuggestion trade = new StrategyRebalanceSuggestionResponse.TradeSuggestion();
            trade.setFundId(holding.getFundId());
            trade.setFundCode(holding.getFundCode());
            trade.setFundName(holding.getFundName());
            trade.setCurrentWeight(holding.getCurrentWeight());
            trade.setTargetWeight(holding.getTargetWeight());
            trade.setWeightDeviation(holding.getDeviation());
            trade.setCurrentMarketValue(currentMarket);
            trade.setTargetMarketValue(targetMarket);
            trade.setDirection(direction);
            trade.setAdjustmentAmount(executableAmount);
            trade.setEstimatedShare(holding.getFundNav() == null || holding.getFundNav().compareTo(BigDecimal.ZERO) == 0
                    ? BigDecimal.ZERO
                    : executableAmount.divide(holding.getFundNav(), 6, RoundingMode.HALF_UP));
            trade.setFeeAmount(executableAmount.multiply(FEE_RATE).setScale(2, RoundingMode.HALF_UP));
            trade.setReason(reason);
            trades.add(trade);
        }

        BigDecimal buyCapacity = availableCash.add(sellTotal);
        boolean cashShortage = buyTotal.compareTo(buyCapacity) > 0;
        if (cashShortage && buyTotal.compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal scale = buyCapacity.divide(buyTotal, 6, RoundingMode.HALF_UP);
            buyTotal = BigDecimal.ZERO;
            for (StrategyRebalanceSuggestionResponse.TradeSuggestion trade : trades) {
                if ("BUY".equals(trade.getDirection())) {
                    BigDecimal scaled = trade.getAdjustmentAmount().multiply(scale).setScale(2, RoundingMode.HALF_UP);
                    trade.setAdjustmentAmount(scaled);
                    trade.setEstimatedShare(trade.getEstimatedShare().multiply(scale).setScale(6, RoundingMode.HALF_UP));
                    trade.setFeeAmount(scaled.multiply(FEE_RATE).setScale(2, RoundingMode.HALF_UP));
                    trade.setReason("可用现金不足，按低配比例分配买入金额");
                    buyTotal = buyTotal.add(scaled);
                }
            }
        }

        StrategyRebalanceSuggestionResponse response = new StrategyRebalanceSuggestionResponse();
        response.setStrategyId(strategyId);
        response.setSourceType(current.getSourceType());
        response.setSourceLabel(current.getSourceLabel());
        response.setTotalAsset(totalAsset);
        response.setAvailableCash(availableCash);
        response.setEstimatedBuyAmount(buyTotal.setScale(2, RoundingMode.HALF_UP));
        response.setEstimatedSellAmount(sellTotal.setScale(2, RoundingMode.HALF_UP));
        response.setEstimatedFee(trades.stream().map(StrategyRebalanceSuggestionResponse.TradeSuggestion::getFeeAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP));
        response.setCashShortage(cashShortage);
        response.setTrades(trades);
        response.setBeforeHoldings(current.getHoldings());
        response.setMessages(new ArrayList<>(evaluateTriggerReasons(current, rule, false)));
        if (cashShortage) {
            response.getMessages().add("可用现金不足，已按低配比例缩放买入建议，避免负现金");
        }
        fillAfterHoldingsAndComparisons(response, current);
        response.setRiskBefore(toRiskChange(current.getHoldings(), current.getCashRatio()));
        BigDecimal afterCash = availableCash.add(response.getEstimatedSellAmount()).subtract(response.getEstimatedBuyAmount()).subtract(response.getEstimatedFee());
        BigDecimal afterCashRatio = totalAsset.compareTo(BigDecimal.ZERO) == 0 ? BigDecimal.ZERO : afterCash.max(BigDecimal.ZERO).divide(totalAsset, 6, RoundingMode.HALF_UP);
        response.setRiskAfter(toRiskChange(response.getAfterHoldings(), afterCashRatio));
        return response;
    }

    private void fillAfterHoldingsAndComparisons(StrategyRebalanceSuggestionResponse response, StrategyHoldingCurrentResponse current) {
        Map<Long, StrategyRebalanceSuggestionResponse.TradeSuggestion> tradeMap = response.getTrades().stream()
                .collect(Collectors.toMap(StrategyRebalanceSuggestionResponse.TradeSuggestion::getFundId, Function.identity(), (left, right) -> right));
        List<StrategyHoldingCurrentResponse.HoldingItem> after = new ArrayList<>();
        List<StrategyRebalanceSuggestionResponse.ComparisonItem> comparisons = new ArrayList<>();
        for (StrategyHoldingCurrentResponse.HoldingItem before : current.getHoldings()) {
            StrategyRebalanceSuggestionResponse.TradeSuggestion trade = tradeMap.get(before.getFundId());
            BigDecimal beforeMarket = valueOr(before.getMarketValue(), BigDecimal.ZERO);
            BigDecimal afterMarket = beforeMarket;
            if (trade != null && "BUY".equals(trade.getDirection())) {
                afterMarket = afterMarket.add(trade.getAdjustmentAmount());
            } else if (trade != null && "SELL".equals(trade.getDirection())) {
                afterMarket = afterMarket.subtract(trade.getAdjustmentAmount()).max(BigDecimal.ZERO);
            }
            BigDecimal afterWeight = current.getTotalAsset().compareTo(BigDecimal.ZERO) == 0
                    ? BigDecimal.ZERO
                    : afterMarket.divide(current.getTotalAsset(), 6, RoundingMode.HALF_UP);

            StrategyHoldingCurrentResponse.HoldingItem item = copyHolding(before);
            item.setMarketValue(afterMarket.setScale(2, RoundingMode.HALF_UP));
            item.setCurrentWeight(afterWeight);
            item.setActualWeight(afterWeight);
            item.setDeviation(afterWeight.subtract(valueOr(item.getTargetWeight(), BigDecimal.ZERO)).setScale(6, RoundingMode.HALF_UP));
            item.setAbsDeviation(item.getDeviation().abs());
            item.setRiskStatus(item.getAbsDeviation().compareTo(DEFAULT_DEVIATION_THRESHOLD) > 0 ? "ATTENTION" : "NORMAL");
            after.add(item);

            StrategyRebalanceSuggestionResponse.ComparisonItem comparison = new StrategyRebalanceSuggestionResponse.ComparisonItem();
            comparison.setFundId(before.getFundId());
            comparison.setFundCode(before.getFundCode());
            comparison.setFundName(before.getFundName());
            comparison.setBeforeWeight(before.getCurrentWeight());
            comparison.setAfterWeight(afterWeight);
            comparison.setTargetWeight(before.getTargetWeight());
            comparison.setBeforeMarketValue(beforeMarket.setScale(2, RoundingMode.HALF_UP));
            comparison.setAfterMarketValue(afterMarket.setScale(2, RoundingMode.HALF_UP));
            comparisons.add(comparison);
        }
        response.setAfterHoldings(after);
        response.setComparisons(comparisons);
    }

    private StrategyHoldingCurrentResponse buildCurrentHoldings(
            Strategy strategy,
            List<StrategyHolding> targets,
            BigDecimal totalOverride,
            BigDecimal cashOverride
    ) {
        Map<Long, StrategyHolding> targetMap = targets.stream()
                .collect(Collectors.toMap(StrategyHolding::getFundId, Function.identity(), (left, right) -> right, LinkedHashMap::new));
        Set<Long> fundIds = new LinkedHashSet<>(targetMap.keySet());
        Map<Long, Fund> fundMap = loadFundMap(fundIds);
        Map<Long, FundCompany> companyMap = loadCompanyMap(fundMap.values());

        StrategyHoldingCurrentResponse response = new StrategyHoldingCurrentResponse();
        response.setStrategyId(strategy.getId());
        response.setStrategyCode(strategy.getStrategyCode());
        response.setStrategyName(strategy.getStrategyName());

        PortfolioProduct product = firstListedProduct(strategy.getId());
        // Target weights describe the model, not actual post-settlement positions. Cash is part of AUM.
        if (product != null) {
            List<WealthAccount> accounts = wealthAccountMapper.selectList(new LambdaQueryWrapper<WealthAccount>()
                    .eq(WealthAccount::getProductId, product.getId())
                    .in(WealthAccount::getStatus, "ACTIVE", "OPEN").eq(WealthAccount::getIsTestData, false));
            BigDecimal bookTotal = accounts.stream().map(WealthAccount::getTotalAsset).filter(Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            if (bookTotal.signum() > 0) {
                List<AccountPosition> lines = wealthAccountMapper.aggregateProductPositions(product.getId());
                BigDecimal bookCash = accounts.stream().map(WealthAccount::getAvailableCash).filter(Objects::nonNull)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);
                BigDecimal totalAsset = positiveOrDefault(totalOverride, bookTotal);
                BigDecimal cash = cashOverride != null ? cashOverride : bookCash.multiply(totalAsset).divide(bookTotal, 2, RoundingMode.HALF_UP);
                BigDecimal invested = lines.stream().map(AccountPosition::getMarketValue).reduce(BigDecimal.ZERO, BigDecimal::add);
                BigDecimal scale = (cashOverride != null && invested.signum() > 0)
                        ? totalAsset.subtract(cash).max(BigDecimal.ZERO).divide(invested, 14, RoundingMode.HALF_UP)
                        : totalAsset.divide(bookTotal, 14, RoundingMode.HALF_UP);
                Map<Long, BigDecimal> weights = new LinkedHashMap<>();
                fundIds.forEach(id -> weights.put(id, BigDecimal.ZERO));
                for (AccountPosition line : lines) {
                    fundIds.add(line.getFundId());
                    weights.put(line.getFundId(), line.getMarketValue().multiply(scale).divide(totalAsset, 14, RoundingMode.HALF_UP));
                }
                if (fundIds.size() != fundMap.size()) {
                    fundMap = loadFundMap(fundIds);
                    companyMap = loadCompanyMap(fundMap.values());
                }
                boolean preview=totalOverride!=null||cashOverride!=null;
                response.setSourceType(preview?"PREVIEW":"REAL_PRODUCT");
                response.setSourceLabel((preview?"金额试算 · ":"实际持仓 · ")+product.getProductName());
                lines.stream().map(AccountPosition::getUpdatedAt).filter(Objects::nonNull).max(LocalDateTime::compareTo)
                        .ifPresent(stamp -> response.setSnapshotDate(stamp.toLocalDate()));
                response.setTotalAsset(totalAsset);
                response.setCashAmount(cash);
                response.setCashRatio(cash.divide(totalAsset, 6, RoundingMode.HALF_UP));
                response.setHoldings(buildHoldingItems(fundIds, targetMap, weights, totalAsset, fundMap, companyMap));
                Map<Long, BigDecimal> units = lines.stream().collect(Collectors.toMap(AccountPosition::getFundId, AccountPosition::getShareAmount));
                response.getHoldings().forEach(item -> item.setFundShare(units.getOrDefault(item.getFundId(), BigDecimal.ZERO)
                        .multiply(scale).setScale(6, RoundingMode.HALF_UP)));
                response.setAssetAllocations(buildAssetItems(strategy.getId(), response.getHoldings(), totalAsset));
                return response;
            }
        }

        if(totalOverride!=null){
            if(cashOverride!=null && cashOverride.compareTo(totalOverride)!=0)
                throw new BusinessException(400,"没有持仓时仅支持全现金试算");
            response.setSourceType("PREVIEW");
            response.setSourceLabel("全现金建仓试算，不生成任务");
            response.setTotalAsset(totalOverride);
            response.setCashAmount(totalOverride);
            response.setCashRatio(BigDecimal.ONE);
            response.setHoldings(buildHoldingItems(fundIds,targetMap,Map.of(),totalOverride,fundMap,companyMap));
            response.setAssetAllocations(buildAssetItems(strategy.getId(),response.getHoldings(),totalOverride));
            return response;
        }
        response.setSourceType("UNAVAILABLE");
        response.setSourceLabel(product==null?"无在售产品，暂无账户持仓":"尚无有效账户资产");
        return response;
    }

    private List<StrategyHoldingCurrentResponse.HoldingItem> buildHoldingItems(
            Set<Long> fundIds,
            Map<Long, StrategyHolding> targetMap,
            Map<Long, BigDecimal> actualWeights,
            BigDecimal totalAsset,
            Map<Long, Fund> fundMap,
            Map<Long, FundCompany> companyMap
    ) {
        List<StrategyHoldingCurrentResponse.HoldingItem> items = new ArrayList<>();
        for (Long fundId : fundIds) {
            Fund fund = fundMap.get(fundId);
            StrategyHolding target = targetMap.get(fundId);
            BigDecimal targetWeight = target == null ? BigDecimal.ZERO : valueOr(target.getTargetWeight(), BigDecimal.ZERO);
            BigDecimal currentWeight = valueOr(actualWeights.get(fundId), BigDecimal.ZERO);
            BigDecimal marketValue = totalAsset.multiply(currentWeight).setScale(2, RoundingMode.HALF_UP);
            BigDecimal nav = fund == null ? null : fund.getLatestNav();

            StrategyHoldingCurrentResponse.HoldingItem item = new StrategyHoldingCurrentResponse.HoldingItem();
            item.setFundId(fundId);
            item.setFundCode(fund == null ? null : fund.getFundCode());
            item.setFundName(fund == null ? null : fund.getFundName());
            item.setFundType(fund == null ? null : fund.getFundType());
            item.setAssetClass(assetClassOf(fund == null ? null : fund.getFundType()));
            item.setIndustryName(industryNameOf(fund == null ? null : fund.getFundType()));
            FundCompany company = fund == null ? null : companyMap.get(fund.getCompanyId());
            item.setCompanyName(company == null ? "未归属基金公司" : company.getCompanyName());
            item.setFundNav(nav);
            item.setFundShare(nav==null || nav.signum()<=0 ? null : marketValue.divide(nav, 6, RoundingMode.HALF_UP));
            item.setMarketValue(marketValue);
            item.setCurrentWeight(currentWeight.setScale(6, RoundingMode.HALF_UP));
            item.setActualWeight(item.getCurrentWeight());
            item.setTargetWeight(targetWeight.setScale(6, RoundingMode.HALF_UP));
            item.setDeviation(item.getCurrentWeight().subtract(item.getTargetWeight()).setScale(6, RoundingMode.HALF_UP));
            item.setAbsDeviation(item.getDeviation().abs());
            item.setRiskStatus(item.getAbsDeviation().compareTo(DEFAULT_DEVIATION_THRESHOLD) > 0 ? "ATTENTION" : "NORMAL");
            items.add(item);
        }
        return items.stream()
                .sorted(Comparator.comparing(StrategyHoldingCurrentResponse.HoldingItem::getTargetWeight, Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();
    }

    private List<StrategyHoldingCurrentResponse.AssetItem> buildAssetItems(
            Long strategyId,
            List<StrategyHoldingCurrentResponse.HoldingItem> holdings,
            BigDecimal totalAsset
    ) {
        Map<String, BigDecimal> currentWeights = holdings.stream()
                .collect(Collectors.groupingBy(StrategyHoldingCurrentResponse.HoldingItem::getAssetClass, LinkedHashMap::new,
                        Collectors.mapping(item -> valueOr(item.getCurrentWeight(), BigDecimal.ZERO), Collectors.reducing(BigDecimal.ZERO, BigDecimal::add))));
        Map<String, BigDecimal> marketValues = holdings.stream()
                .collect(Collectors.groupingBy(StrategyHoldingCurrentResponse.HoldingItem::getAssetClass, LinkedHashMap::new,
                        Collectors.mapping(item -> valueOr(item.getMarketValue(), BigDecimal.ZERO), Collectors.reducing(BigDecimal.ZERO, BigDecimal::add))));
        List<StrategyAssetAllocation> targets = strategyAssetAllocationMapper.selectList(new LambdaQueryWrapper<StrategyAssetAllocation>()
                .eq(StrategyAssetAllocation::getStrategyId, strategyId)
                .orderByAsc(StrategyAssetAllocation::getSortNo)
                .orderByAsc(StrategyAssetAllocation::getId));
        Map<String, BigDecimal> targetWeights = targets.stream()
                .collect(Collectors.toMap(item -> normalizeAssetType(item.getAssetType()), item -> valueOr(item.getTargetRatio(), BigDecimal.ZERO), (left, right) -> right, LinkedHashMap::new));
        Set<String> assetTypes = new LinkedHashSet<>();
        assetTypes.addAll(targetWeights.keySet());
        assetTypes.addAll(currentWeights.keySet());
        List<StrategyHoldingCurrentResponse.AssetItem> items = new ArrayList<>();
        for (String assetType : assetTypes) {
            BigDecimal current = valueOr(currentWeights.get(assetType), BigDecimal.ZERO);
            BigDecimal target = valueOr(targetWeights.get(assetType), BigDecimal.ZERO);
            StrategyHoldingCurrentResponse.AssetItem item = new StrategyHoldingCurrentResponse.AssetItem();
            item.setAssetType(assetType);
            item.setAssetName(assetNameOf(assetType));
            item.setCurrentWeight(current.setScale(6, RoundingMode.HALF_UP));
            item.setTargetWeight(target.setScale(6, RoundingMode.HALF_UP));
            item.setDeviation(current.subtract(target).setScale(6, RoundingMode.HALF_UP));
            item.setMarketValue(valueOr(marketValues.get(assetType), totalAsset.multiply(current)).setScale(2, RoundingMode.HALF_UP));
            items.add(item);
        }
        return items;
    }

    private List<String> evaluateTriggerReasons(StrategyHoldingCurrentResponse current, StrategyRebalanceRule rule, boolean manual) {
        List<String> reasons = new ArrayList<>();
        BigDecimal fundThreshold = valueOr(rule.getDeviationThreshold(), DEFAULT_DEVIATION_THRESHOLD);
        BigDecimal singleFundThreshold = valueOr(rule.getSingleFundThreshold(), fundThreshold);
        BigDecimal assetThreshold = valueOr(rule.getAssetClassThreshold(), DEFAULT_ASSET_THRESHOLD);
        BigDecimal singleLimit = valueOr(rule.getMaxSingleFundWeight(), DEFAULT_SINGLE_FUND_LIMIT);
        BigDecimal companyLimit = valueOr(rule.getMaxCompanyConcentration(), DEFAULT_COMPANY_LIMIT);
        BigDecimal industryLimit = valueOr(rule.getMaxIndustryConcentration(), DEFAULT_INDUSTRY_LIMIT);
        BigDecimal cashLimit = valueOr(rule.getCashReserveRatio(), DEFAULT_CASH_RATIO);

        current.getHoldings().stream()
                .filter(item -> valueOr(item.getAbsDeviation(), BigDecimal.ZERO).compareTo(singleFundThreshold) > 0)
                .findFirst()
                .ifPresent(item -> reasons.add(item.getFundName() + "基金权重偏离超过阈值"));
        current.getAssetAllocations().stream()
                .filter(item -> valueOr(item.getDeviation(), BigDecimal.ZERO).abs().compareTo(assetThreshold) > 0)
                .findFirst()
                .ifPresent(item -> reasons.add(item.getAssetName() + "资产类别偏离超过阈值"));
        current.getHoldings().stream()
                .filter(item -> valueOr(item.getCurrentWeight(), BigDecimal.ZERO).compareTo(singleLimit) > 0)
                .findFirst()
                .ifPresent(item -> reasons.add(item.getFundName() + "单只基金权重超过上限"));
        Map<String, BigDecimal> companyWeights = groupWeight(current.getHoldings(), StrategyHoldingCurrentResponse.HoldingItem::getCompanyName);
        companyWeights.entrySet().stream()
                .filter(entry -> entry.getValue().compareTo(companyLimit) > 0)
                .findFirst()
                .ifPresent(entry -> reasons.add(entry.getKey() + "基金公司集中度超过上限"));
        Map<String, BigDecimal> industryWeights = groupWeight(current.getHoldings(), StrategyHoldingCurrentResponse.HoldingItem::getIndustryName);
        industryWeights.entrySet().stream()
                .filter(entry -> entry.getValue().compareTo(industryLimit) > 0)
                .findFirst()
                .ifPresent(entry -> reasons.add(entry.getKey() + "行业集中度超过上限"));
        if (valueOr(current.getCashRatio(), BigDecimal.ZERO).compareTo(cashLimit) < 0) {
            reasons.add("现金比例低于最低保留要求");
        }
        if (rule.getNextCheckTime() != null && !rule.getNextCheckTime().isAfter(LocalDateTime.now())
                && Set.of("PERIODIC", "HYBRID").contains(defaultText(rule.getRebalanceMode(), "THRESHOLD"))) {
            reasons.add("达到周期调仓日");
        }
        if (manual || "MANUAL".equals(defaultText(rule.getRebalanceMode(), ""))) {
            reasons.add("投资顾问手工发起");
        }
        if (reasons.isEmpty() && maxAbs(current.getHoldings(), StrategyHoldingCurrentResponse.HoldingItem::getDeviation).compareTo(fundThreshold) > 0) {
            reasons.add("组合权重偏离超过规则阈值");
        }
        return reasons.stream().distinct().toList();
    }

    private List<String> validateAfterRebalance(StrategyRebalanceSuggestionResponse response) {
        List<String> validations = new ArrayList<>();
        BigDecimal weightSum = response.getAfterHoldings().stream()
                .map(StrategyHoldingCurrentResponse.HoldingItem::getCurrentWeight)
                .map(value -> valueOr(value, BigDecimal.ZERO))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        validations.add(weightSum.subtract(BigDecimal.ONE).abs().compareTo(new BigDecimal("0.050000")) <= 0
                ? "调整后基金权重接近100%"
                : "调整后权重合计需继续复核");
        validations.add(response.getRiskAfter().getMaxSingleFundWeight().compareTo(DEFAULT_SINGLE_FUND_LIMIT) <= 0
                ? "单只基金权重未超过默认上限"
                : "单只基金权重仍需关注");
        validations.add(response.getRiskAfter().getCompanyConcentration().compareTo(DEFAULT_COMPANY_LIMIT) <= 0
                ? "基金公司集中度通过校验"
                : "基金公司集中度仍需复核");
        validations.add(response.getRiskAfter().getIndustryConcentration().compareTo(DEFAULT_INDUSTRY_LIMIT) <= 0
                ? "行业集中度通过校验"
                : "行业集中度仍需复核");
        validations.add(Boolean.TRUE.equals(response.getCashShortage()) ? "买入金额已按可用现金约束调整" : "现金约束通过校验");
        return validations;
    }

    private StrategyRebalanceSuggestionResponse.RiskChange toRiskChange(List<StrategyHoldingCurrentResponse.HoldingItem> holdings, BigDecimal cashRatio) {
        StrategyRebalanceSuggestionResponse.RiskChange risk = new StrategyRebalanceSuggestionResponse.RiskChange();
        risk.setMaxSingleFundWeight(holdings.stream()
                .map(StrategyHoldingCurrentResponse.HoldingItem::getCurrentWeight)
                .map(value -> valueOr(value, BigDecimal.ZERO))
                .max(BigDecimal::compareTo)
                .orElse(BigDecimal.ZERO));
        risk.setCompanyConcentration(groupWeight(holdings, StrategyHoldingCurrentResponse.HoldingItem::getCompanyName).values().stream()
                .max(BigDecimal::compareTo)
                .orElse(BigDecimal.ZERO));
        risk.setIndustryConcentration(groupWeight(holdings, StrategyHoldingCurrentResponse.HoldingItem::getIndustryName).values().stream()
                .max(BigDecimal::compareTo)
                .orElse(BigDecimal.ZERO));
        risk.setCashRatio(valueOr(cashRatio, BigDecimal.ZERO));
        risk.setMaxDeviation(maxAbs(holdings, StrategyHoldingCurrentResponse.HoldingItem::getDeviation));
        risk.setRiskLevel(risk.getMaxDeviation().compareTo(DEFAULT_DEVIATION_THRESHOLD) > 0 ? "ATTENTION" : "NORMAL");
        return risk;
    }

    private void validateRuleRequest(StrategyRebalanceRuleRequest request) {
        if (request.getThreshold() != null && request.getThreshold().compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessException(400, "threshold must be greater than or equal to 0");
        }
        if (!StringUtils.hasText(request.getCycle())) {
            throw new BusinessException(400, "cycle cannot be blank");
        }
        String cycle = request.getCycle().trim().toUpperCase(Locale.ROOT);
        if (!CYCLES.contains(cycle)) {
            throw new BusinessException(400, "unsupported rebalance cycle");
        }
        if (StringUtils.hasText(request.getRebalanceMode())) {
            String mode = request.getRebalanceMode().trim().toUpperCase(Locale.ROOT);
            if (!MODES.contains(mode)) {
                throw new BusinessException(400, "unsupported rebalance mode");
            }
        }
        if (request.getMinTradeAmount() != null && request.getMinTradeAmount().compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessException(400, "minTradeAmount must be greater than or equal to 0");
        }
        if (StringUtils.hasText(request.getStatus())) {
            normalizeRuleStatus(request.getStatus());
        }
    }

    private void fillRule(StrategyRebalanceRule rule, Long strategyId, StrategyRebalanceRuleRequest request) {
        BigDecimal deviationThreshold = firstNonNull(request.getDeviationThreshold(), request.getThreshold(), DEFAULT_DEVIATION_THRESHOLD);
        rule.setStrategyId(strategyId);
        rule.setRuleName(defaultText(request.getRuleName(), "策略再平衡规则"));
        rule.setRebalanceMode(normalizeOptional(request.getRebalanceMode(), "THRESHOLD"));
        rule.setThresholdValue(deviationThreshold);
        rule.setCycle(request.getCycle().trim().toUpperCase(Locale.ROOT));
        rule.setDeviationThreshold(deviationThreshold);
        rule.setSingleFundThreshold(valueOr(request.getSingleFundThreshold(), deviationThreshold));
        rule.setAssetClassThreshold(valueOr(request.getAssetClassThreshold(), DEFAULT_ASSET_THRESHOLD));
        rule.setMinTradeAmount(valueOr(request.getMinTradeAmount(), DEFAULT_MIN_TRADE_AMOUNT));
        rule.setMinTradeRatio(valueOr(request.getMinTradeRatio(), DEFAULT_MIN_TRADE_RATIO));
        rule.setMaxSingleFundWeight(valueOr(request.getMaxSingleFundWeight(), DEFAULT_SINGLE_FUND_LIMIT));
        rule.setMaxCompanyConcentration(valueOr(request.getMaxCompanyConcentration(), DEFAULT_COMPANY_LIMIT));
        rule.setMaxIndustryConcentration(valueOr(request.getMaxIndustryConcentration(), DEFAULT_INDUSTRY_LIMIT));
        rule.setCashReserveRatio(valueOr(request.getCashReserveRatio(), DEFAULT_CASH_RATIO));
        rule.setEnabled(request.getEnabled() == null || request.getEnabled());
        rule.setStatus(StringUtils.hasText(request.getStatus()) ? normalizeRuleStatus(request.getStatus()) : (Boolean.FALSE.equals(request.getEnabled()) ? "INACTIVE" : "ACTIVE"));
        rule.setNextCheckTime(request.getNextCheckTime());
    }

    private String normalizeRuleStatus(String status) {
        if (!StringUtils.hasText(status)) {
            throw new BusinessException(400, "status cannot be blank");
        }
        String normalized = status.trim().toUpperCase(Locale.ROOT);
        if (!RULE_STATUSES.contains(normalized)) {
            throw new BusinessException(400, "unsupported rebalance rule status");
        }
        return normalized;
    }

    private StrategyRebalanceRule latestRule(Long strategyId) {
        return strategyRebalanceRuleMapper.selectOne(new LambdaQueryWrapper<StrategyRebalanceRule>()
                .eq(StrategyRebalanceRule::getStrategyId, strategyId)
                .orderByDesc(StrategyRebalanceRule::getUpdatedAt)
                .orderByDesc(StrategyRebalanceRule::getId)
                .last("LIMIT 1"));
    }

    private StrategyRebalanceRule defaultRuleIfAbsent(Long strategyId) {
        StrategyRebalanceRule rule = latestRule(strategyId);
        if (rule != null) {
            if (rule.getDeviationThreshold() == null) {
                rule.setDeviationThreshold(valueOr(rule.getThresholdValue(), DEFAULT_DEVIATION_THRESHOLD));
            }
            return rule;
        }
        StrategyRebalanceRule fallback = new StrategyRebalanceRule();
        fallback.setStrategyId(strategyId);
        fallback.setRuleName("默认再平衡规则");
        fallback.setRebalanceMode("THRESHOLD");
        fallback.setCycle("MONTHLY");
        fallback.setThresholdValue(DEFAULT_DEVIATION_THRESHOLD);
        fallback.setDeviationThreshold(DEFAULT_DEVIATION_THRESHOLD);
        fallback.setSingleFundThreshold(DEFAULT_DEVIATION_THRESHOLD);
        fallback.setAssetClassThreshold(DEFAULT_ASSET_THRESHOLD);
        fallback.setMinTradeAmount(DEFAULT_MIN_TRADE_AMOUNT);
        fallback.setMinTradeRatio(DEFAULT_MIN_TRADE_RATIO);
        fallback.setMaxSingleFundWeight(DEFAULT_SINGLE_FUND_LIMIT);
        fallback.setMaxCompanyConcentration(DEFAULT_COMPANY_LIMIT);
        fallback.setMaxIndustryConcentration(DEFAULT_INDUSTRY_LIMIT);
        fallback.setCashReserveRatio(DEFAULT_CASH_RATIO);
        fallback.setEnabled(true);
        fallback.setStatus("ACTIVE");
        return fallback;
    }

    private Strategy requireStrategy(Long strategyId) {
        Strategy strategy = strategyMapper.selectById(strategyId);
        if (strategy == null) {
            throw new BusinessException(404, "strategy does not exist");
        }
        return strategy;
    }

    private void assertStrategyMutable(Long strategyId) {
        Strategy strategy = requireStrategy(strategyId);
        if ("ARCHIVED".equalsIgnoreCase(strategy.getStatus())) {
            throw new BusinessException(400, "archived strategy cannot be modified");
        }
    }

    private List<StrategyHolding> loadTargetHoldings(Long strategyId) {
        return strategyHoldingMapper.selectList(new LambdaQueryWrapper<StrategyHolding>()
                .eq(StrategyHolding::getStrategyId, strategyId)
                .orderByAsc(StrategyHolding::getSortNo)
                .orderByAsc(StrategyHolding::getId));
    }

    private PortfolioProduct firstListedProduct(Long strategyId) {
        return portfolioProductMapper.selectOne(new LambdaQueryWrapper<PortfolioProduct>()
                .eq(PortfolioProduct::getStrategyId, strategyId)
                .eq(PortfolioProduct::getStatus, "LISTED")
                .orderByDesc(PortfolioProduct::getUpdatedAt)
                .orderByDesc(PortfolioProduct::getId)
                .last("LIMIT 1"));
    }

    private Map<Long, Fund> loadFundMap(Set<Long> fundIds) {
        if (fundIds.isEmpty()) {
            return Map.of();
        }
        return fundMapper.selectBatchIds(fundIds).stream()
                .collect(Collectors.toMap(Fund::getId, Function.identity(), (left, right) -> right));
    }

    private Map<Long, FundCompany> loadCompanyMap(Iterable<Fund> funds) {
        Set<Long> companyIds = new LinkedHashSet<>();
        for (Fund fund : funds) {
            if (fund != null && fund.getCompanyId() != null) {
                companyIds.add(fund.getCompanyId());
            }
        }
        if (companyIds.isEmpty()) {
            return Map.of();
        }
        return fundCompanyMapper.selectBatchIds(companyIds).stream()
                .collect(Collectors.toMap(FundCompany::getId, Function.identity(), (left, right) -> right));
    }

    private RebalanceTaskDetailItemResponse toDetailResponse(RebalanceTaskDetail detail, String fundCode, String fundName) {
        RebalanceTaskDetailItemResponse response = new RebalanceTaskDetailItemResponse();
        response.setDetailId(detail.getId());
        response.setTaskId(detail.getTaskId());
        response.setFundId(detail.getFundId());
        response.setFundCode(fundCode);
        response.setFundName(fundName);
        response.setCurrentWeight(detail.getCurrentWeight());
        response.setTargetWeight(detail.getTargetWeight());
        response.setWeightDeviation(detail.getWeightDeviation());
        response.setCurrentMarketValue(detail.getCurrentMarketValue());
        response.setTargetMarketValue(detail.getTargetMarketValue());
        response.setAdjustmentDirection(detail.getAdjustmentDirection());
        response.setAdjustmentAmount(detail.getAdjustmentAmount());
        response.setEstimatedShare(detail.getEstimatedShare());
        response.setReason(detail.getReason());
        response.setOldWeight(detail.getOldWeight());
        response.setNewWeight(detail.getNewWeight());
        response.setDiffWeight(detail.getDiffWeight());
        response.setTradeDirection(detail.getTradeDirection());
        response.setEstimateAmount(detail.getEstimateAmount());
        return response;
    }

    private StrategyRebalanceRuleResponse toRuleResponse(StrategyRebalanceRule rule) {
        StrategyRebalanceRuleResponse response = new StrategyRebalanceRuleResponse();
        response.setRuleId(rule.getId());
        response.setStrategyId(rule.getStrategyId());
        response.setRuleName(rule.getRuleName());
        response.setRebalanceMode(rule.getRebalanceMode());
        response.setThreshold(valueOr(rule.getThresholdValue(), rule.getDeviationThreshold()));
        response.setCycle(rule.getCycle());
        response.setDeviationThreshold(valueOr(rule.getDeviationThreshold(), rule.getThresholdValue()));
        response.setSingleFundThreshold(rule.getSingleFundThreshold());
        response.setAssetClassThreshold(rule.getAssetClassThreshold());
        response.setMinTradeAmount(rule.getMinTradeAmount());
        response.setMinTradeRatio(rule.getMinTradeRatio());
        response.setMaxSingleFundWeight(rule.getMaxSingleFundWeight());
        response.setMaxCompanyConcentration(rule.getMaxCompanyConcentration());
        response.setMaxIndustryConcentration(rule.getMaxIndustryConcentration());
        response.setCashReserveRatio(rule.getCashReserveRatio());
        response.setEnabled(rule.getEnabled());
        response.setLastCheckTime(rule.getLastCheckTime());
        response.setNextCheckTime(rule.getNextCheckTime());
        response.setStatus(rule.getStatus());
        response.setCreatedAt(rule.getCreatedAt());
        response.setUpdatedAt(rule.getUpdatedAt());
        return response;
    }

    private StrategyRebalanceRecordResponse toRecordResponse(StrategyRebalanceRecord record) {
        StrategyRebalanceRecordResponse response = new StrategyRebalanceRecordResponse();
        response.setRecordId(record.getId());
        response.setStrategyId(record.getStrategyId());
        response.setBeforeSnapshot(record.getBeforeSnapshot());
        response.setAfterSnapshot(record.getAfterSnapshot());
        response.setReason(record.getReason());
        response.setStatus(record.getStatus());
        response.setCreatedBy(record.getCreatedBy());
        response.setCreatedAt(record.getCreatedAt());
        return response;
    }

    private StrategyHoldingCurrentResponse.HoldingItem copyHolding(StrategyHoldingCurrentResponse.HoldingItem source) {
        StrategyHoldingCurrentResponse.HoldingItem item = new StrategyHoldingCurrentResponse.HoldingItem();
        item.setFundId(source.getFundId());
        item.setFundCode(source.getFundCode());
        item.setFundName(source.getFundName());
        item.setFundType(source.getFundType());
        item.setAssetClass(source.getAssetClass());
        item.setCompanyName(source.getCompanyName());
        item.setIndustryName(source.getIndustryName());
        item.setFundNav(source.getFundNav());
        item.setFundShare(source.getFundShare());
        item.setMarketValue(source.getMarketValue());
        item.setCurrentWeight(source.getCurrentWeight());
        item.setActualWeight(source.getActualWeight());
        item.setTargetWeight(source.getTargetWeight());
        item.setDeviation(source.getDeviation());
        item.setAbsDeviation(source.getAbsDeviation());
        item.setRiskStatus(source.getRiskStatus());
        return item;
    }

    private Map<String, BigDecimal> groupWeight(List<StrategyHoldingCurrentResponse.HoldingItem> holdings, Function<StrategyHoldingCurrentResponse.HoldingItem, String> classifier) {
        return holdings.stream()
                .collect(Collectors.groupingBy(item -> defaultText(classifier.apply(item), "未分类"), LinkedHashMap::new,
                        Collectors.mapping(item -> valueOr(item.getCurrentWeight(), BigDecimal.ZERO), Collectors.reducing(BigDecimal.ZERO, BigDecimal::add))));
    }

    private <T> BigDecimal maxAbs(List<T> items, Function<T, BigDecimal> getter) {
        return items.stream()
                .map(getter)
                .filter(Objects::nonNull)
                .map(BigDecimal::abs)
                .max(BigDecimal::compareTo)
                .orElse(BigDecimal.ZERO)
                .setScale(6, RoundingMode.HALF_UP);
    }

    private String assetClassOf(String fundType) {
        String normalized = normalizeOptional(fundType, "OTHER");
        if (normalized.contains("债券") || normalized.contains("固收")) return "FIXED_INCOME";
        if (normalized.contains("股票") || normalized.contains("混合") || normalized.startsWith("FOF")) return "EQUITY";
        if (normalized.contains("商品")) return "COMMODITY";
        if (Set.of("INDEX", "STOCK", "EQUITY", "MIXED", "FOF").contains(normalized)) {
            return "EQUITY";
        }
        if ("BOND".equals(normalized) || "FIXED_INCOME".equals(normalized)) {
            return "FIXED_INCOME";
        }
        if ("MONEY".equals(normalized) || "CASH".equals(normalized) || "MONEY_MARKET".equals(normalized)) {
            return "MONEY_MARKET";
        }
        if ("COMMODITY".equals(normalized)) {
            return "COMMODITY";
        }
        if ("QDII".equals(normalized) || "OVERSEAS".equals(normalized)) {
            return "OVERSEAS";
        }
        return "OTHER";
    }

    private String normalizeAssetType(String assetType) {
        String normalized = normalizeOptional(assetType, "OTHER");
        if ("BOND".equals(normalized)) {
            return "FIXED_INCOME";
        }
        if ("MONEY".equals(normalized) || "CASH".equals(normalized)) {
            return "MONEY_MARKET";
        }
        return normalized;
    }

    private String industryNameOf(String fundType) {
        return switch (assetClassOf(fundType)) {
            case "EQUITY" -> "权益资产";
            case "FIXED_INCOME" -> "固收资产";
            case "MONEY_MARKET" -> "现金管理";
            case "COMMODITY" -> "商品及另类";
            case "OVERSEAS" -> "海外资产";
            default -> "其他资产";
        };
    }

    private String assetNameOf(String assetType) {
        return switch (normalizeAssetType(assetType)) {
            case "EQUITY" -> "权益类资产";
            case "FIXED_INCOME" -> "固收类资产";
            case "MONEY_MARKET" -> "货币现金类";
            case "COMMODITY" -> "商品及另类";
            case "OVERSEAS" -> "海外资产";
            default -> "其他资产";
        };
    }

    private BigDecimal valueOr(BigDecimal value, BigDecimal fallback) {
        return value == null ? fallback : value;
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

    private BigDecimal positiveOrDefault(BigDecimal value, BigDecimal fallback) {
        return value != null && value.compareTo(BigDecimal.ZERO) > 0 ? value : valueOr(fallback, BigDecimal.ZERO);
    }

    private String defaultText(String value, String fallback) {
        return StringUtils.hasText(value) ? value.trim() : fallback;
    }

    private String normalizeOptional(String value, String fallback) {
        return StringUtils.hasText(value) ? value.trim().toUpperCase(Locale.ROOT) : fallback;
    }

    private String generateTaskNo(Long strategyId) {
        return "SRB" + LocalDateTime.now().format(TASK_NO_FORMAT)
                + String.format("%03d%05d", strategyId % 1000, Math.abs(System.nanoTime() % 100000));
    }
}
