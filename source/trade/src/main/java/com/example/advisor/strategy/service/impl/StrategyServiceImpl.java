package com.example.advisor.strategy.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.fund.entity.Fund;
import com.example.advisor.fund.mapper.FundMapper;
import com.example.advisor.strategy.dto.StrategyAssetAllocationRequest;
import com.example.advisor.strategy.dto.StrategyAssetAllocationResponse;
import com.example.advisor.strategy.dto.StrategyBacktestMetricsResponse;
import com.example.advisor.strategy.dto.StrategyChartsResponse;
import com.example.advisor.strategy.dto.StrategyCreateRequest;
import com.example.advisor.strategy.dto.StrategyDetailResponse;
import com.example.advisor.strategy.dto.StrategyHoldingItemRequest;
import com.example.advisor.strategy.dto.StrategyHoldingResponse;
import com.example.advisor.strategy.dto.StrategyHoldingSaveRequest;
import com.example.advisor.strategy.dto.StrategyPerformanceResponse;
import com.example.advisor.strategy.dto.StrategyQueryRequest;
import com.example.advisor.strategy.dto.StrategyRiskMetricResponse;
import com.example.advisor.strategy.dto.StrategyRiskValidationRequest;
import com.example.advisor.strategy.dto.StrategyRiskValidationResponse;
import com.example.advisor.strategy.dto.StrategyResponse;
import com.example.advisor.strategy.dto.StrategyStatusUpdateRequest;
import com.example.advisor.strategy.dto.StrategyUpdateRequest;
import com.example.advisor.strategy.dto.StrategyWeightValidationRequest;
import com.example.advisor.strategy.dto.StrategyWeightValidationResponse;
import com.example.advisor.strategy.entity.Strategy;
import com.example.advisor.strategy.entity.StrategyAssetAllocation;
import com.example.advisor.strategy.entity.StrategyBacktest;
import com.example.advisor.strategy.entity.StrategyHolding;
import com.example.advisor.strategy.entity.StrategyPerformance;
import com.example.advisor.strategy.entity.StrategyRebalanceRecord;
import com.example.advisor.strategy.entity.StrategyRiskMetric;
import com.example.advisor.strategy.entity.StrategyWarning;
import com.example.advisor.strategy.mapper.StrategyAssetAllocationMapper;
import com.example.advisor.strategy.mapper.StrategyBacktestMapper;
import com.example.advisor.strategy.mapper.StrategyHoldingMapper;
import com.example.advisor.strategy.mapper.StrategyMapper;
import com.example.advisor.strategy.mapper.StrategyPerformanceMapper;
import com.example.advisor.strategy.mapper.StrategyRebalanceRecordMapper;
import com.example.advisor.strategy.mapper.StrategyRiskMetricMapper;
import com.example.advisor.strategy.mapper.StrategyWarningMapper;
import com.example.advisor.strategy.service.StrategyBacktestService;
import com.example.advisor.strategy.service.StrategyHoldingService;
import com.example.advisor.strategy.service.StrategyService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class StrategyServiceImpl implements StrategyService {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final StrategyMapper strategyMapper;
    private final StrategyHoldingService strategyHoldingService;
    private final StrategyHoldingMapper strategyHoldingMapper;
    private final StrategyAssetAllocationMapper strategyAssetAllocationMapper;
    private final StrategyPerformanceMapper strategyPerformanceMapper;
    private final StrategyRiskMetricMapper strategyRiskMetricMapper;
    private final StrategyBacktestService strategyBacktestService;
    private final StrategyBacktestMapper strategyBacktestMapper;
    private final StrategyRebalanceRecordMapper strategyRebalanceRecordMapper;
    private final StrategyWarningMapper strategyWarningMapper;
    private final FundMapper fundMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createStrategy(StrategyCreateRequest request) {
        validateCreateRequest(request);
        String strategyCode = request.getStrategyCode().trim();
        assertStrategyCodeNotDuplicated(strategyCode);

        Strategy strategy = new Strategy();
        fillStrategy(strategy, request);
        strategy.setStatus(normalizeStatus(StringUtils.hasText(request.getStatus()) ? request.getStatus() : "DRAFT"));
        strategy.setVersion(1);
        var actor=com.example.advisor.auth.service.impl.WorkspaceAccess.requireOperator();
        strategy.setCreatorId(actor.id());
        strategy.setCreatorName(actor.name());

        try {
            int insertCount = strategyMapper.insert(strategy);
            if (insertCount != 1 || strategy.getId() == null) {
                throw new BusinessException(500, "strategy create failed");
            }
        } catch (DataIntegrityViolationException ex) {
            throw new BusinessException(400, "strategyCode already exists");
        }
        if (!CollectionUtils.isEmpty(request.getAssetAllocations())) {
            saveAssetAllocation(strategy.getId(), request.getAssetAllocations());
        }
        if (!CollectionUtils.isEmpty(request.getHoldings())) {
            StrategyHoldingSaveRequest holdings = new StrategyHoldingSaveRequest();
            holdings.setStrategyId(strategy.getId());
            holdings.setHoldings(request.getHoldings());
            strategyHoldingService.saveHoldings(holdings);
        }
        // A new strategy has no realized history. Estimates are stored only with its backtest.
        return strategy.getId();
    }

    @Override
    public PageResult<StrategyResponse> searchStrategies(StrategyQueryRequest request) {
        Page<StrategyResponse> page = new Page<>(request.getPageNo(), request.getPageSize());
        Page<StrategyResponse> resultPage = strategyMapper.selectStrategyPage(page, request);
        return PageResult.<StrategyResponse>builder()
                .records(resultPage.getRecords())
                .total(resultPage.getTotal())
                .pageNo(resultPage.getCurrent())
                .pageSize(resultPage.getSize())
                .build();
    }

    @Override
    public StrategyDetailResponse getStrategyDetail(Long strategyId) {
        StrategyResponse strategy = strategyMapper.selectStrategyDetail(strategyId);
        if (strategy == null) {
            throw new BusinessException(404, "strategy does not exist");
        }
        StrategyDetailResponse detail = new StrategyDetailResponse();
        detail.setStrategyId(strategy.getStrategyId());
        detail.setStrategyCode(strategy.getStrategyCode());
        detail.setStrategyName(strategy.getStrategyName());
        detail.setStrategyType(strategy.getStrategyType());
        detail.setRiskLevel(strategy.getRiskLevel());
        detail.setInvestmentObjective(strategy.getInvestmentObjective());
        detail.setInvestmentHorizon(strategy.getInvestmentHorizon());
        detail.setTargetReturn(strategy.getTargetReturn());
        detail.setMaxDrawdownLimit(strategy.getMaxDrawdownLimit());
        detail.setApplicableCustomer(strategy.getApplicableCustomer());
        detail.setDescription(strategy.getDescription());
        detail.setStatus(strategy.getStatus());
        detail.setVersion(strategy.getVersion());
        detail.setCreatorName(strategy.getCreatorName());
        detail.setCreatedAt(strategy.getCreatedAt());
        detail.setUpdatedAt(strategy.getUpdatedAt());
        detail.setAssetAllocations(listAssetAllocation(strategyId));
        detail.setHoldings(strategyHoldingService.listHoldings(strategyId));
        detail.setBacktests(strategyBacktestService.listBacktests(strategyId));
        detail.setPerformance(listPerformance(strategyId));
        detail.setRiskMetric(getRiskMetric(strategyId));
        return detail;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateStrategy(Long strategyId, StrategyUpdateRequest request) {
        strategyMapper.checkAllocationEditable(strategyId);
        Strategy strategy = requireStrategy(strategyId);
        assertNotArchived(strategy);
        validateUpdateRequest(request);
        String strategyCode = request.getStrategyCode().trim();
        assertStrategyCodeNotDuplicated(strategyId, strategyCode);

        strategy.setStrategyCode(strategyCode);
        strategy.setStrategyName(request.getStrategyName().trim());
        strategy.setStrategyType(normalizeStrategyType(request.getStrategyType()));
        strategy.setRiskLevel(normalizeRiskLevel(request.getRiskLevel()));
        strategy.setInvestmentObjective(trimToNull(request.getInvestmentObjective()));
        strategy.setInvestmentHorizon(trimToNull(request.getInvestmentHorizon()));
        strategy.setTargetReturn(normalizeNullableRatio(request.getTargetReturn()));
        strategy.setMaxDrawdownLimit(normalizeNullableRatio(request.getMaxDrawdownLimit()));
        strategy.setApplicableCustomer(trimToNull(request.getApplicableCustomer()));
        strategy.setDescription(trimToNull(request.getDescription()));
        if (StringUtils.hasText(request.getStatus())) {
            strategy.setStatus(normalizeStatus(request.getStatus()));
        }
        strategy.setVersion((strategy.getVersion() == null ? 1 : strategy.getVersion()) + 1);
        int updateCount = strategyMapper.updateById(strategy);
        if (updateCount != 1) {
            throw new BusinessException(500, "strategy update failed");
        }
        if (request.getAssetAllocations() != null) {
            saveAssetAllocation(strategyId, request.getAssetAllocations());
        }
        if (request.getHoldings() != null) {
            StrategyHoldingSaveRequest holdings = new StrategyHoldingSaveRequest();
            holdings.setStrategyId(strategyId);
            holdings.setHoldings(request.getHoldings());
            strategyHoldingService.saveHoldings(holdings);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateStatus(Long strategyId, StrategyStatusUpdateRequest request) {
        Strategy strategy = requireStrategy(strategyId);
        if ("ARCHIVED".equalsIgnoreCase(strategy.getStatus())) {
            throw new BusinessException(400, "archived strategy cannot change status");
        }
        strategy.setStatus(normalizeStatus(request.getStatus()));
        int updateCount = strategyMapper.updateById(strategy);
        if (updateCount != 1) {
            throw new BusinessException(500, "strategy status update failed");
        }
    }

    @Override
    public StrategyChartsResponse getStrategyCharts(Long strategyId) {
        StrategyResponse strategy = strategyMapper.selectStrategyDetail(strategyId);
        if (strategy == null) {
            throw new BusinessException(404, "strategy does not exist");
        }

        StrategyChartsResponse response = new StrategyChartsResponse();
        response.setStrategyInfo(strategy);
        response.setAssetAllocationPie(listAssetAllocation(strategyId).stream()
                .map(item -> toNameValue(item.getAssetType(), percentValue(item.getTargetRatio())))
                .toList());
        List<StrategyHoldingResponse> holdings = strategyHoldingService.listHoldings(strategyId);
        response.setHoldingWeightPie(holdings.stream().map(this::toHoldingWeightItem).toList());
        response.setHoldingContributionBar(holdings.stream()
                .filter(holding -> holding.getReturn1y()!=null)
                .map(holding -> toNameValue(holding.getFundName(), holding.getTargetWeight().multiply(holding.getReturn1y())))
                .toList());

        StrategyBacktest latestBacktest = strategyBacktestMapper.selectOne(new LambdaQueryWrapper<StrategyBacktest>()
                .eq(StrategyBacktest::getStrategyId, strategyId)
                .eq(StrategyBacktest::getStatus, "SUCCESS")
                .orderByDesc(StrategyBacktest::getFinishedAt)
                .orderByDesc(StrategyBacktest::getId).last("LIMIT 1"));
        if(latestBacktest!=null) response.setLatestBacktestMetrics(toMetrics(latestBacktest));
        List<StrategyPerformanceResponse> performances = listPerformance(strategyId);
        response.setBacktestNavLine(performances.stream().map(item -> toNavPoint(item.getPerformanceDate(), item.getNavValue())).toList());
        response.setCumulativeReturnLine(performances.stream().map(item -> toNavPoint(item.getPerformanceDate(), item.getCumulativeReturn())).toList());
        response.setBenchmarkNavLine(performances.stream().map(item -> toNavPoint(item.getPerformanceDate(), item.getBenchmarkNav())).toList());
        BigDecimal peak=BigDecimal.ZERO;
        for(var sample:performances){
            if(sample.getNavValue()==null || sample.getNavValue().signum()<=0)continue;
            peak=peak.max(sample.getNavValue());
            response.getDrawdownLine().add(toNavPoint(sample.getPerformanceDate(),
                    sample.getNavValue().divide(peak,8,RoundingMode.HALF_UP).subtract(BigDecimal.ONE)));
        }
        response.setRebalanceTimeline(strategyRebalanceRecordMapper.selectList(new LambdaQueryWrapper<StrategyRebalanceRecord>()
                        .eq(StrategyRebalanceRecord::getStrategyId, strategyId)
                        .orderByDesc(StrategyRebalanceRecord::getCreatedAt)
                        .last("LIMIT 20")).stream()
                .map(this::toTimelineItem)
                .toList());
        var warnings = strategyWarningMapper.selectList(new LambdaQueryWrapper<StrategyWarning>()
                .eq(StrategyWarning::getStrategyId, strategyId)
                .orderByAsc(StrategyWarning::getWarningTime));
        response.setWarningTrend(buildWarningTrend(warnings));
        response.setWarningLevelDistribution(buildWarningLevelDistribution(warnings));
        return response;
    }

    @Override
    public List<StrategyHoldingResponse> listFunds(Long strategyId) {
        return strategyHoldingService.listHoldings(strategyId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveFunds(Long strategyId, StrategyHoldingSaveRequest request) {
        request.setStrategyId(strategyId);
        strategyHoldingService.saveHoldings(request);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteFund(Long strategyId, Long fundId) {
        strategyMapper.checkAllocationEditable(strategyId);
        requireStrategy(strategyId);
        strategyHoldingMapper.delete(new LambdaQueryWrapper<StrategyHolding>()
                .eq(StrategyHolding::getStrategyId, strategyId)
                .eq(StrategyHolding::getFundId, fundId));
        BigDecimal total = strategyHoldingMapper.selectList(new LambdaQueryWrapper<StrategyHolding>()
                        .eq(StrategyHolding::getStrategyId, strategyId)).stream()
                .map(StrategyHolding::getTargetWeight)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (total.compareTo(new BigDecimal("0.9999")) < 0 || total.compareTo(new BigDecimal("1.0001")) > 0) {
            throw new BusinessException(400, "删除后基金权重合计不等于100%，请重新保存权重");
        }
    }

    @Override
    public List<StrategyAssetAllocationResponse> listAssetAllocation(Long strategyId) {
        requireStrategy(strategyId);
        return strategyAssetAllocationMapper.selectList(new LambdaQueryWrapper<StrategyAssetAllocation>()
                        .eq(StrategyAssetAllocation::getStrategyId, strategyId)
                        .orderByAsc(StrategyAssetAllocation::getSortNo)
                        .orderByAsc(StrategyAssetAllocation::getId)).stream()
                .map(this::toAllocationResponse)
                .toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveAssetAllocation(Long strategyId, List<StrategyAssetAllocationRequest> requests) {
        strategyMapper.checkAllocationEditable(strategyId);
        requireStrategy(strategyId);
        var units=validateAllocations(requests);
        strategyAssetAllocationMapper.delete(new LambdaQueryWrapper<StrategyAssetAllocation>()
                .eq(StrategyAssetAllocation::getStrategyId, strategyId));
        for (StrategyAssetAllocationRequest request : requests) {
            StrategyAssetAllocation allocation = new StrategyAssetAllocation();
            allocation.setStrategyId(strategyId);
            allocation.setAssetType(normalizeAssetType(request.getAssetType()));
            allocation.setTargetRatio(units.ratio(request.getTargetRatio()));
            allocation.setLowerLimit(units.ratio(request.getLowerLimit()));
            allocation.setUpperLimit(units.ratio(request.getUpperLimit()));
            allocation.setSortNo(request.getSortNo() == null ? 0 : request.getSortNo());
            strategyAssetAllocationMapper.insert(allocation);
        }
    }

    @Override
    public StrategyWeightValidationResponse validateWeights(StrategyWeightValidationRequest request) {
        StrategyWeightValidationResponse response = new StrategyWeightValidationResponse();
        if (CollectionUtils.isEmpty(request.getHoldings())) {
            response.getErrors().add("至少选择一只成分基金");
            response.setValid(false);
            return response;
        }
        var units=StrategyWeights.holdings(request.getHoldings());
        BigDecimal totalPercent = BigDecimal.ZERO;
        Set<Long> fundIds = new HashSet<>();
        List<Long> orderedFundIds = new ArrayList<>();
        for (StrategyHoldingItemRequest holding : request.getHoldings()) {
            if (holding.getFundId() == null || holding.getFundId() <= 0) {
                response.getErrors().add("成分基金不能为空");
                continue;
            }
            if (!fundIds.add(holding.getFundId())) {
                response.getErrors().add("同一基金不能重复加入策略");
            }
            BigDecimal weight = units.percent(holding.getTargetWeight());
            totalPercent = totalPercent.add(weight);
            if (weight.compareTo(BigDecimal.ZERO) <= 0) {
                response.getErrors().add("基金权重不能为负或为0");
            }
            if (weight.compareTo(BigDecimal.valueOf(30)) > 0) {
                response.getErrors().add("单只基金权重 " + weight.setScale(2, RoundingMode.HALF_UP) + "%，超过策略上限30%");
            }
            orderedFundIds.add(holding.getFundId());
        }
        response.setTotalWeight(totalPercent.setScale(2, RoundingMode.HALF_UP));
        if (totalPercent.compareTo(BigDecimal.valueOf(99.99)) < 0 || totalPercent.compareTo(BigDecimal.valueOf(100.01)) > 0) {
            response.getErrors().add("基金权重合计必须等于100%");
        }

        Map<Long, Fund> funds = fundMapper.selectBatchIds(orderedFundIds).stream().collect(Collectors.toMap(Fund::getId, fund -> fund));
        if (funds.size() != fundIds.size()) {
            response.getErrors().add("存在无效或已停用基金");
        }
        if (!CollectionUtils.isEmpty(request.getAssetAllocations())) {
            Map<String, BigDecimal> targets = allocationTargetPercent(request.getAssetAllocations());
            Map<String, BigDecimal> fundWeights = new HashMap<>();
            for (StrategyHoldingItemRequest holding : request.getHoldings()) {
                Fund fund = funds.get(holding.getFundId());
                if (fund == null) {
                    continue;
                }
                String assetType = assetTypeOfFund(fund);
                fundWeights.merge(assetType, units.percent(holding.getTargetWeight()), BigDecimal::add);
            }
            for (Map.Entry<String, BigDecimal> entry : targets.entrySet()) {
                BigDecimal fundWeight = fundWeights.getOrDefault(entry.getKey(), BigDecimal.ZERO);
                StrategyWeightValidationResponse.AllocationDifference diff = new StrategyWeightValidationResponse.AllocationDifference();
                diff.setAssetType(entry.getKey());
                diff.setTargetRatio(entry.getValue().setScale(2, RoundingMode.HALF_UP));
                diff.setFundWeight(fundWeight.setScale(2, RoundingMode.HALF_UP));
                diff.setDifference(fundWeight.subtract(entry.getValue()).setScale(2, RoundingMode.HALF_UP));
                response.getAssetAllocationDifference().add(diff);
                if (diff.getDifference().abs().compareTo(new BigDecimal("0.01")) > 0) {
                    response.getWarnings().add("资产类别" + entry.getKey() + "基金权重与目标比例存在偏差");
                }
            }
        }
        response.setValid(response.getErrors().isEmpty());
        return response;
    }

    @Override
    public StrategyRiskValidationResponse validateRisk(StrategyRiskValidationRequest request) {
        StrategyRiskValidationResponse response = new StrategyRiskValidationResponse();
        var units=StrategyWeights.holdings(request.getHoldings());
        String riskLevel = normalizeRiskLevel(request.getRiskLevel());
        response.setStrategyRiskLevel(riskLevel);
        Map<Long, Fund> funds = fundMapper.selectBatchIds(request.getHoldings().stream().map(StrategyHoldingItemRequest::getFundId).toList()).stream()
                .collect(Collectors.toMap(Fund::getId, fund -> fund));
        int strategyRiskOrder = riskOrder(riskLevel);
        BigDecimal highRiskWeight = BigDecimal.ZERO;
        Map<Long, BigDecimal> companyWeights = new HashMap<>();
        int maxFundRisk = 0;
        for (StrategyHoldingItemRequest holding : request.getHoldings()) {
            Fund fund = funds.get(holding.getFundId());
            if (fund == null) {
                response.getBlockedReasons().add("存在无效基金");
                continue;
            }
            BigDecimal weight = units.percent(holding.getTargetWeight());
            int fundRisk = fund.getRiskLevel() == null ? 3 : fund.getRiskLevel();
            maxFundRisk = Math.max(maxFundRisk, fundRisk);
            if (fundRisk > strategyRiskOrder + 1) {
                response.getWarnings().add("基金" + fund.getFundName() + "风险等级高于策略目标风险");
            }
            if (fundRisk >= 5) {
                highRiskWeight = highRiskWeight.add(weight);
            }
            companyWeights.merge(fund.getCompanyId(), weight, BigDecimal::add);
            if (weight.compareTo(BigDecimal.valueOf(30)) > 0) {
                response.getBlockedReasons().add("单只基金权重 " + weight.setScale(2, RoundingMode.HALF_UP) + "%，超过策略上限30%");
            }
        }
        if (strategyRiskOrder <= 2 && highRiskWeight.compareTo(BigDecimal.valueOf(10)) > 0) {
            response.getBlockedReasons().add("高风险基金合计权重 " + highRiskWeight.setScale(2, RoundingMode.HALF_UP) + "%，不适合中低风险策略");
        }
        companyWeights.forEach((companyId, weight) -> {
            if (weight.compareTo(BigDecimal.valueOf(45)) > 0) {
                response.getWarnings().add("同一基金公司权重 " + weight.setScale(2, RoundingMode.HALF_UP) + "%，集中度偏高");
            }
        });
        Map<String, BigDecimal> allocation = allocationTargetPercent(request.getAssetAllocations());
        if (allocation.getOrDefault("MONEY_MARKET", BigDecimal.ZERO).compareTo(BigDecimal.valueOf(5)) < 0) {
            response.getWarnings().add("货币类资产比例低于最低流动性要求5%");
        }
        if (allocation.getOrDefault("EQUITY", BigDecimal.ZERO).compareTo(BigDecimal.valueOf(80)) > 0) {
            response.getWarnings().add("权益资产比例偏高，请关注净值波动");
        }
        if (allocation.getOrDefault("OVERSEAS", BigDecimal.ZERO).compareTo(BigDecimal.valueOf(30)) > 0) {
            response.getWarnings().add("海外资产比例偏高，请关注汇率风险");
        }
        response.setFundRiskExposure("最高成分基金风险等级R" + (maxFundRisk == 0 ? "-" : maxFundRisk));
        response.setConcentrationRisk(companyWeights.values().stream().max(Comparator.naturalOrder())
                .map(value -> "最高基金公司集中度" + value.setScale(2, RoundingMode.HALF_UP) + "%")
                .orElse("暂无集中度风险"));
        response.setLiquidityRisk("货币类资产比例" + allocation.getOrDefault("MONEY_MARKET", BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP) + "%");
        response.setStatus(response.getBlockedReasons().isEmpty() ? (response.getWarnings().isEmpty() ? "PASS" : "WARNING") : "BLOCKED");
        return response;
    }

    @Override
    public List<StrategyPerformanceResponse> listPerformance(Long strategyId) {
        requireStrategy(strategyId);
        return strategyPerformanceMapper.selectList(new LambdaQueryWrapper<StrategyPerformance>()
                        .eq(StrategyPerformance::getStrategyId, strategyId)
                        .orderByAsc(StrategyPerformance::getPerformanceDate)).stream()
                .map(this::toPerformanceResponse)
                .toList();
    }

    @Override
    public StrategyRiskMetricResponse getRiskMetric(Long strategyId) {
        requireStrategy(strategyId);
        StrategyRiskMetric metric = strategyRiskMetricMapper.selectOne(new LambdaQueryWrapper<StrategyRiskMetric>()
                .eq(StrategyRiskMetric::getStrategyId, strategyId)
                .orderByDesc(StrategyRiskMetric::getCalculationDate)
                .orderByDesc(StrategyRiskMetric::getId)
                .last("LIMIT 1"));
        return metric == null ? null : toRiskMetricResponse(metric);
    }

    private void fillStrategy(Strategy strategy, StrategyCreateRequest request) {
        strategy.setStrategyCode(request.getStrategyCode().trim());
        strategy.setStrategyName(request.getStrategyName().trim());
        strategy.setStrategyType(normalizeStrategyType(request.getStrategyType()));
        strategy.setRiskLevel(normalizeRiskLevel(request.getRiskLevel()));
        strategy.setInvestmentObjective(trimToNull(request.getInvestmentObjective()));
        strategy.setInvestmentHorizon(trimToNull(request.getInvestmentHorizon()));
        strategy.setTargetReturn(normalizeNullableRatio(request.getTargetReturn()));
        strategy.setMaxDrawdownLimit(normalizeNullableRatio(request.getMaxDrawdownLimit()));
        strategy.setApplicableCustomer(trimToNull(request.getApplicableCustomer()));
        strategy.setDescription(trimToNull(request.getDescription()));
    }

    private void validateCreateRequest(StrategyCreateRequest request) {
        if (!StringUtils.hasText(request.getStrategyCode())) {
            throw new BusinessException(400, "strategyCode cannot be blank");
        }
        if (!StringUtils.hasText(request.getStrategyName())) {
            throw new BusinessException(400, "strategyName cannot be blank");
        }
        if (!StringUtils.hasText(request.getStrategyType())) {
            throw new BusinessException(400, "strategyType cannot be blank");
        }
        if (!StringUtils.hasText(request.getRiskLevel())) {
            throw new BusinessException(400, "riskLevel cannot be blank");
        }
    }

    private void validateUpdateRequest(StrategyUpdateRequest request) {
        if (!StringUtils.hasText(request.getStrategyCode())) {
            throw new BusinessException(400, "strategyCode cannot be blank");
        }
        if (!StringUtils.hasText(request.getStrategyName())) {
            throw new BusinessException(400, "strategyName cannot be blank");
        }
        if (!StringUtils.hasText(request.getStrategyType())) {
            throw new BusinessException(400, "strategyType cannot be blank");
        }
        if (!StringUtils.hasText(request.getRiskLevel())) {
            throw new BusinessException(400, "riskLevel cannot be blank");
        }
    }

    private StrategyWeights validateAllocations(List<StrategyAssetAllocationRequest> requests) {
        if (CollectionUtils.isEmpty(requests) || requests.size() < 2) {
            throw new BusinessException(400, "至少配置两类资产");
        }
        var units=StrategyWeights.assets(requests);
        Set<String> types = new HashSet<>();
        BigDecimal total = BigDecimal.ZERO;
        for (StrategyAssetAllocationRequest request : requests) {
            String assetType = normalizeAssetType(request.getAssetType());
            if (!types.add(assetType)) {
                throw new BusinessException(400, "不允许重复资产类型");
            }
            BigDecimal target = units.percent(request.getTargetRatio());
            BigDecimal lower = request.getLowerLimit() == null ? BigDecimal.ZERO : units.percent(request.getLowerLimit());
            BigDecimal upper = request.getUpperLimit() == null ? HUNDRED : units.percent(request.getUpperLimit());
            if (target.compareTo(BigDecimal.ZERO) < 0 || target.compareTo(HUNDRED) > 0 || upper.compareTo(HUNDRED) > 0) {
                throw new BusinessException(400, "资产比例必须在0到100%之间");
            }
            if (lower.compareTo(target) > 0 || upper.compareTo(target) < 0) {
                throw new BusinessException(400, "资产比例上下限必须覆盖目标比例");
            }
            total = total.add(target);
        }
        if (total.compareTo(BigDecimal.valueOf(99.99)) < 0 || total.compareTo(BigDecimal.valueOf(100.01)) > 0) {
            throw new BusinessException(400, "资产配置目标比例合计必须等于100%");
        }
        return units;
    }

    private void assertStrategyCodeNotDuplicated(String strategyCode) {
        long count = strategyMapper.selectCount(new LambdaQueryWrapper<Strategy>()
                .eq(Strategy::getStrategyCode, strategyCode));
        if (count > 0) {
            throw new BusinessException(400, "strategyCode already exists");
        }
    }

    private void assertStrategyCodeNotDuplicated(Long strategyId, String strategyCode) {
        long count = strategyMapper.selectCount(new LambdaQueryWrapper<Strategy>()
                .eq(Strategy::getStrategyCode, strategyCode)
                .ne(Strategy::getId, strategyId));
        if (count > 0) {
            throw new BusinessException(400, "strategyCode already exists");
        }
    }

    private Strategy requireStrategy(Long strategyId) {
        Strategy strategy = strategyMapper.selectById(strategyId);
        if (strategy == null) {
            throw new BusinessException(404, "strategy does not exist");
        }
        return strategy;
    }

    private void assertNotArchived(Strategy strategy) {
        if ("ARCHIVED".equalsIgnoreCase(strategy.getStatus())) {
            throw new BusinessException(400, "archived strategy cannot be modified");
        }
    }

    private String normalizeStrategyType(String strategyType) {
        if (!StringUtils.hasText(strategyType)) {
            throw new BusinessException(400, "strategyType cannot be blank");
        }
        String normalized = strategyType.trim().toUpperCase(Locale.ROOT);
        if ("ASSET_ALLOC".equals(normalized) || "FUND_ALLOCATION".equals(normalized)) {
            return "ASSET_ALLOCATION";
        }
        if (!Set.of("ASSET_ALLOCATION", "FOF", "INDEX_PORTFOLIO", "TIMING").contains(normalized)) {
            throw new BusinessException(400, "unsupported strategy type");
        }
        return normalized;
    }

    private String normalizeRiskLevel(String riskLevel) {
        if (!StringUtils.hasText(riskLevel)) {
            throw new BusinessException(400, "riskLevel cannot be blank");
        }
        String normalized = riskLevel.trim().toUpperCase(Locale.ROOT);
        Map<String, String> aliases = Map.of(
                "R1", "LOW",
                "R2", "MEDIUM_LOW",
                "R3", "MEDIUM",
                "R4", "MEDIUM_HIGH",
                "R5", "HIGH"
        );
        return aliases.getOrDefault(normalized, normalized);
    }

    private String normalizeStatus(String status) {
        if (!StringUtils.hasText(status)) {
            throw new BusinessException(400, "status cannot be blank");
        }
        String normalized = status.trim().toUpperCase(Locale.ROOT);
        if ("PAUSED".equals(normalized)) {
            return "INACTIVE";
        }
        if (!Set.of("DRAFT", "ACTIVE", "INACTIVE", "ARCHIVED").contains(normalized)) {
            throw new BusinessException(400, "unsupported strategy status");
        }
        return normalized;
    }

    private String normalizeAssetType(String assetType) {
        if (!StringUtils.hasText(assetType)) {
            throw new BusinessException(400, "assetType cannot be blank");
        }
        String normalized = assetType.trim().toUpperCase(Locale.ROOT);
        if (!Set.of("EQUITY", "FIXED_INCOME", "MONEY_MARKET", "COMMODITY", "OVERSEAS", "OTHER").contains(normalized)) {
            throw new BusinessException(400, "unsupported asset type");
        }
        return normalized;
    }

    private BigDecimal normalizeRatio(BigDecimal value) {
        if (value == null) {
            return null;
        }
        return value.compareTo(BigDecimal.ONE) > 0 ? value.divide(HUNDRED, 6, RoundingMode.HALF_UP) : value;
    }

    private BigDecimal normalizeNullableRatio(BigDecimal value) {
        return value == null ? null : normalizeRatio(value);
    }

    private BigDecimal percentValue(BigDecimal value) {
        if (value == null) {
            return BigDecimal.ZERO;
        }
        return value.compareTo(BigDecimal.ONE) <= 0 ? value.multiply(HUNDRED) : value;
    }

    private BigDecimal nvl(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private int riskOrder(String riskLevel) {
        return switch (normalizeRiskLevel(riskLevel)) {
            case "LOW" -> 1;
            case "MEDIUM_LOW" -> 2;
            case "MEDIUM" -> 3;
            case "MEDIUM_HIGH" -> 4;
            case "HIGH" -> 5;
            default -> 3;
        };
    }

    private String assetTypeOfFund(Fund fund) {
        String type = String.valueOf(fund.getFundType()).toUpperCase(Locale.ROOT);
        if (type.contains("BOND") || type.contains("债")) return "FIXED_INCOME";
        if (type.contains("MONEY") || type.contains("货币")) return "MONEY_MARKET";
        if (type.contains("COMMODITY") || type.contains("商品")) return "COMMODITY";
        if (type.contains("QDII") || type.contains("OVERSEAS")) return "OVERSEAS";
        if (type.contains("STOCK") || type.contains("EQUITY") || type.contains("MIXED") || type.contains("INDEX") || type.contains("股") || type.contains("混合") || type.contains("指数")) return "EQUITY";
        return "OTHER";
    }

    private Map<String, BigDecimal> allocationTargetPercent(List<StrategyAssetAllocationRequest> allocations) {
        if (CollectionUtils.isEmpty(allocations)) {
            return new LinkedHashMap<>();
        }
        Map<String, BigDecimal> result = new LinkedHashMap<>();
        var units=StrategyWeights.assets(allocations);
        for (StrategyAssetAllocationRequest allocation : allocations) {
            result.put(normalizeAssetType(allocation.getAssetType()), units.percent(allocation.getTargetRatio()));
        }
        return result;
    }

    private StrategyAssetAllocationResponse toAllocationResponse(StrategyAssetAllocation allocation) {
        StrategyAssetAllocationResponse response = new StrategyAssetAllocationResponse();
        response.setId(allocation.getId());
        response.setStrategyId(allocation.getStrategyId());
        response.setAssetType(allocation.getAssetType());
        response.setTargetRatio(allocation.getTargetRatio());
        response.setLowerLimit(allocation.getLowerLimit());
        response.setUpperLimit(allocation.getUpperLimit());
        response.setSortNo(allocation.getSortNo());
        return response;
    }

    private StrategyPerformanceResponse toPerformanceResponse(StrategyPerformance performance) {
        StrategyPerformanceResponse response = new StrategyPerformanceResponse();
        response.setId(performance.getId());
        response.setStrategyId(performance.getStrategyId());
        response.setPerformanceDate(performance.getPerformanceDate());
        response.setNavValue(performance.getNavValue());
        response.setDailyReturn(performance.getDailyReturn());
        response.setCumulativeReturn(performance.getCumulativeReturn());
        response.setBenchmarkNav(performance.getBenchmarkNav());
        return response;
    }

    private StrategyRiskMetricResponse toRiskMetricResponse(StrategyRiskMetric metric) {
        StrategyRiskMetricResponse response = new StrategyRiskMetricResponse();
        response.setId(metric.getId());
        response.setStrategyId(metric.getStrategyId());
        response.setCalculationDate(metric.getCalculationDate());
        response.setAnnualReturn(metric.getAnnualReturn());
        response.setAnnualVolatility(metric.getAnnualVolatility());
        response.setMaxDrawdown(metric.getMaxDrawdown());
        response.setSharpeRatio(metric.getSharpeRatio());
        response.setSortinoRatio(metric.getSortinoRatio());
        response.setCalmarRatio(metric.getCalmarRatio());
        return response;
    }

    private StrategyChartsResponse.NameValueItem toHoldingWeightItem(StrategyHoldingResponse holding) {
        return toNameValue(StringUtils.hasText(holding.getFundName()) ? holding.getFundName() : String.valueOf(holding.getFundId()), percentValue(holding.getTargetWeight()));
    }

    private StrategyBacktestMetricsResponse toMetrics(StrategyBacktest backtest) {
        StrategyBacktestMetricsResponse response = new StrategyBacktestMetricsResponse();
        response.setBacktestId(backtest.getId());
        response.setStrategyId(backtest.getStrategyId());
        response.setStartDate(backtest.getStartDate());
        response.setEndDate(backtest.getEndDate());
        response.setAnnualReturn(backtest.getAnnualReturn());
        response.setMaxDrawdown(backtest.getMaxDrawdown());
        response.setVolatility(backtest.getVolatility());
        response.setSharpeRatio(backtest.getSharpeRatio());
        response.setDescription(backtest.getDescription());
        return response;
    }

    private StrategyChartsResponse.NavPoint toNavPoint(LocalDate date, BigDecimal value) {
        StrategyChartsResponse.NavPoint point = new StrategyChartsResponse.NavPoint();
        point.setDate(date);
        point.setValue(value == null ? BigDecimal.ZERO : value);
        return point;
    }

    private StrategyChartsResponse.TimelineItem toTimelineItem(StrategyRebalanceRecord record) {
        StrategyChartsResponse.TimelineItem item = new StrategyChartsResponse.TimelineItem();
        item.setId(record.getId());
        item.setName(StringUtils.hasText(record.getReason()) ? record.getReason() : "调仓记录");
        item.setStatus(record.getStatus());
        item.setTime(record.getCreatedAt());
        return item;
    }

    private List<StrategyChartsResponse.NameValueItem> buildWarningTrend(List<StrategyWarning> warnings) {
        Map<LocalDate, Long> grouped = warnings.stream()
                .filter(warning -> warning.getWarningTime() != null)
                .collect(Collectors.groupingBy(warning -> warning.getWarningTime().toLocalDate(), TreeMap::new, Collectors.counting()));
        return grouped.entrySet().stream()
                .map(entry -> toNameValue(entry.getKey().toString(), BigDecimal.valueOf(entry.getValue())))
                .toList();
    }

    private List<StrategyChartsResponse.NameValueItem> buildWarningLevelDistribution(List<StrategyWarning> warnings) {
        Map<String, Long> grouped = warnings.stream()
                .collect(Collectors.groupingBy(warning -> StringUtils.hasText(warning.getWarningLevel()) ? warning.getWarningLevel() : "UNKNOWN",
                        TreeMap::new, Collectors.counting()));
        return grouped.entrySet().stream()
                .map(entry -> toNameValue(entry.getKey(), BigDecimal.valueOf(entry.getValue())))
                .toList();
    }

    private StrategyChartsResponse.NameValueItem toNameValue(String name, BigDecimal value) {
        StrategyChartsResponse.NameValueItem item = new StrategyChartsResponse.NameValueItem();
        item.setName(name);
        item.setValue(value == null ? BigDecimal.ZERO : value);
        return item;
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

}
