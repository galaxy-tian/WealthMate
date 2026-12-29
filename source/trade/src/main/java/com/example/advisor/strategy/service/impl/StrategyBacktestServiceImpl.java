package com.example.advisor.strategy.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.fund.entity.Fund;
import com.example.advisor.fund.entity.FundNav;
import com.example.advisor.fund.mapper.FundMapper;
import com.example.advisor.fund.mapper.FundNavMapper;
import com.example.advisor.strategy.dto.BacktestQueryRequest;
import com.example.advisor.strategy.dto.StrategyBacktestAssetAllocationResponse;
import com.example.advisor.strategy.dto.StrategyBacktestCompareRequest;
import com.example.advisor.strategy.dto.StrategyBacktestCompareResponse;
import com.example.advisor.strategy.dto.StrategyBacktestCreateRequest;
import com.example.advisor.strategy.dto.StrategyBacktestHoldingResponse;
import com.example.advisor.strategy.dto.StrategyBacktestMetricsResponse;
import com.example.advisor.strategy.dto.StrategyBacktestNavResponse;
import com.example.advisor.strategy.dto.StrategyBacktestResponse;
import com.example.advisor.strategy.dto.StrategyBacktestRunRequest;
import com.example.advisor.strategy.dto.StrategyBacktestStatusResponse;
import com.example.advisor.strategy.dto.StrategyBacktestTradeResponse;
import com.example.advisor.strategy.entity.Strategy;
import com.example.advisor.strategy.entity.StrategyAssetAllocation;
import com.example.advisor.strategy.entity.StrategyBacktest;
import com.example.advisor.strategy.entity.StrategyBacktestAssetSnapshot;
import com.example.advisor.strategy.entity.StrategyBacktestHolding;
import com.example.advisor.strategy.entity.StrategyBacktestNav;
import com.example.advisor.strategy.entity.StrategyBacktestResult;
import com.example.advisor.strategy.entity.StrategyBacktestTrade;
import com.example.advisor.strategy.entity.StrategyHolding;
import com.example.advisor.strategy.mapper.StrategyAssetAllocationMapper;
import com.example.advisor.strategy.mapper.StrategyBacktestAssetSnapshotMapper;
import com.example.advisor.strategy.mapper.StrategyBacktestHoldingMapper;
import com.example.advisor.strategy.mapper.StrategyBacktestMapper;
import com.example.advisor.strategy.mapper.StrategyBacktestNavMapper;
import com.example.advisor.strategy.mapper.StrategyBacktestResultMapper;
import com.example.advisor.strategy.mapper.StrategyBacktestTradeMapper;
import com.example.advisor.strategy.mapper.StrategyHoldingMapper;
import com.example.advisor.strategy.mapper.StrategyMapper;
import com.example.advisor.strategy.service.StrategyBacktestService;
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
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class StrategyBacktestServiceImpl implements StrategyBacktestService {

    private static final BigDecimal DEFAULT_INITIAL_AMOUNT = new BigDecimal("1000000.00");
    private static final BigDecimal DEFAULT_FEE_RATE = new BigDecimal("0.001000");
    private static final BigDecimal DEFAULT_SLIPPAGE_RATE = new BigDecimal("0.000500");
    private static final BigDecimal DEFAULT_RISK_FREE_RATE = new BigDecimal("0.020000");
    private static final BigDecimal WEIGHT_TOLERANCE = new BigDecimal("0.020000");
    private static final DateTimeFormatter BACKTEST_NO_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final StrategyBacktestMapper strategyBacktestMapper;
    private final StrategyBacktestNavMapper strategyBacktestNavMapper;
    private final StrategyBacktestResultMapper strategyBacktestResultMapper;
    private final StrategyBacktestHoldingMapper strategyBacktestHoldingMapper;
    private final StrategyBacktestTradeMapper strategyBacktestTradeMapper;
    private final StrategyBacktestAssetSnapshotMapper strategyBacktestAssetSnapshotMapper;
    private final org.springframework.jdbc.core.JdbcTemplate marketDb;
    private final StrategyMapper strategyMapper;
    private final StrategyHoldingMapper strategyHoldingMapper;
    private final StrategyAssetAllocationMapper strategyAssetAllocationMapper;
    private final FundMapper fundMapper;
    private final FundNavMapper fundNavMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createBacktest(StrategyBacktestCreateRequest request) {
        return createBacktest(request.getStrategyId(), request).getBacktestId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public StrategyBacktestResponse createBacktest(Long strategyId, StrategyBacktestCreateRequest request) {
        request.setStrategyId(strategyId);
        Strategy strategy = requireStrategy(strategyId);
        validateBacktestDates(request.getStartDate(), request.getEndDate());

        StrategyBacktest backtest = new StrategyBacktest();
        backtest.setBacktestNo(buildBacktestNo(strategyId));
        backtest.setBacktestName(trimToDefault(request.getBacktestName(), strategy.getStrategyName() + "回测"));
        backtest.setStrategyId(strategyId);
        backtest.setStrategyVersion(defaultInt(strategy.getVersion(), 1));
        backtest.setStartDate(request.getStartDate());
        backtest.setEndDate(request.getEndDate());
        backtest.setInitialAmount(defaultAmount(request.getInitialAmount()));
        backtest.setBenchmarkType(normalizeBenchmark(request.getBenchmarkType()));
        backtest.setBenchmarkName(switch (backtest.getBenchmarkType()) {
            case "NONE" -> "不设基准（按零收益比较）";
            case "EQUITY_BENCHMARK" -> "股票及股票指数基金日等权";
            case "BOND_BENCHMARK" -> "债券基金日等权";
            case "BALANCED_BENCHMARK" -> "全样本基金日等权";
            default -> throw new BusinessException(400,"未接入自定义基准，请选择已发布的基金样本");
        });
        backtest.setRebalanceCycle(normalizeCycle(request.getRebalanceCycle()));
        backtest.setEnableRebalance(Boolean.FALSE.equals(request.getEnableRebalance()) ? 0 : 1);
        backtest.setBuyFeeRate(defaultRate(request.getBuyFeeRate(), DEFAULT_FEE_RATE));
        backtest.setSellFeeRate(defaultRate(request.getSellFeeRate(), DEFAULT_FEE_RATE));
        backtest.setManagementFeeRate(defaultRate(request.getManagementFeeRate(), BigDecimal.ZERO));
        backtest.setSlippageRate(defaultRate(request.getSlippageRate(), DEFAULT_SLIPPAGE_RATE));
        backtest.setRiskFreeRate(defaultRate(request.getRiskFreeRate(), DEFAULT_RISK_FREE_RATE));
        backtest.setMissingNavMethod(normalizeMissingMethod(request.getMissingNavMethod()));
        backtest.setMinFundCount(Math.max(1, defaultInt(request.getMinFundCount(), 2)));
        backtest.setInitialBuildDay(trimToDefault(request.getInitialBuildDay(), "START_DATE"));
        backtest.setAnnualReturn(zero());
        backtest.setMaxDrawdown(zero());
        backtest.setVolatility(zero());
        backtest.setSharpeRatio(zero());
        backtest.setDescription(trimToDefault(request.getDescription(), "基于本地历史基金净值的策略回测任务。"));
        backtest.setStatus("PENDING");
        backtest.setProgress(0);
        backtest.setCurrentStep("等待执行");
        var actor=com.example.advisor.auth.service.impl.WorkspaceAccess.requireOperator();
        backtest.setCreatorId(actor.id());
        backtest.setCreatorName(actor.name());

        if (strategyBacktestMapper.insert(backtest) != 1 || backtest.getId() == null) {
            throw new BusinessException(500, "回测任务创建失败");
        }

        if (Boolean.TRUE.equals(request.getExecuteNow())) {
            return executeBacktest(backtest.getId());
        }
        return getBacktest(backtest.getId());
    }

    @Override
    public PageResult<StrategyBacktestResponse> searchBacktests(BacktestQueryRequest request) {
        long pageNo = Math.max(1, request.getPageNo());
        long pageSize = Math.min(100, Math.max(1, request.getPageSize()));
        Page<StrategyBacktestResponse> page = new Page<>(pageNo, pageSize);
        Page<StrategyBacktestResponse> resultPage = strategyBacktestMapper.selectBacktestPage(page, request);
        return PageResult.<StrategyBacktestResponse>builder()
                .records(resultPage.getRecords())
                .total(resultPage.getTotal())
                .pageNo(resultPage.getCurrent())
                .pageSize(resultPage.getSize())
                .build();
    }

    @Override
    public List<StrategyBacktestResponse> listBacktests(Long strategyId) {
        requireStrategy(strategyId);
        return strategyBacktestMapper.selectBacktestList(strategyId);
    }

    @Override
    public StrategyBacktestResponse getBacktest(Long backtestId) {
        StrategyBacktestResponse response = strategyBacktestMapper.selectBacktestDetail(backtestId);
        if (response == null) {
            throw new BusinessException(404, "回测任务不存在");
        }
        return response;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public StrategyBacktestResponse runBacktest(Long strategyId, StrategyBacktestRunRequest request) {
        StrategyBacktestCreateRequest createRequest = new StrategyBacktestCreateRequest();
        createRequest.setStrategyId(strategyId);
        createRequest.setStartDate(request.getStartDate());
        createRequest.setEndDate(request.getEndDate());
        createRequest.setBacktestName(trimToDefault(request.getBacktestName(), "即时回测"));
        createRequest.setInitialAmount(firstNonNull(request.getInitialAmount(), request.getInitialCapital(), DEFAULT_INITIAL_AMOUNT));
        createRequest.setBenchmarkType(firstText(request.getBenchmarkType(), request.getBenchmarkCode(), "BALANCED_BENCHMARK"));
        createRequest.setRebalanceCycle(firstText(request.getRebalanceCycle(), request.getRebalanceFrequency(), "MONTHLY"));
        createRequest.setEnableRebalance(request.getEnableRebalance());
        BigDecimal feeRate = request.getFeeRate();
        createRequest.setBuyFeeRate(firstNonNull(request.getBuyFeeRate(), feeRate, DEFAULT_FEE_RATE));
        createRequest.setSellFeeRate(firstNonNull(request.getSellFeeRate(), feeRate, DEFAULT_FEE_RATE));
        createRequest.setManagementFeeRate(defaultRate(request.getManagementFeeRate(), BigDecimal.ZERO));
        createRequest.setSlippageRate(defaultRate(request.getSlippageRate(), DEFAULT_SLIPPAGE_RATE));
        createRequest.setRiskFreeRate(defaultRate(request.getRiskFreeRate(), DEFAULT_RISK_FREE_RATE));
        createRequest.setMissingNavMethod(request.getMissingNavMethod());
        createRequest.setMinFundCount(request.getMinFundCount());
        createRequest.setInitialBuildDay(request.getInitialBuildDay());
        createRequest.setDescription(request.getDescription());
        createRequest.setExecuteNow(true);
        return createBacktest(strategyId, createRequest);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public StrategyBacktestResponse executeBacktest(Long backtestId) {
        StrategyBacktest backtest = requireBacktest(backtestId);
        if ("CANCELLED".equalsIgnoreCase(backtest.getStatus())) {
            throw new BusinessException(400, "已取消的回测任务不能执行");
        }

        if ("SUCCESS".equals(backtest.getStatus()) && com.example.advisor.auth.service.impl.WorkspaceAccess.operator()!=null
                && strategyBacktestMapper.handoffCount(backtestId)>0) {
            throw new BusinessException(400,"交接回测已归档，需要重新计算时请复制任务");
        }
        markRunning(backtest);
        clearBacktestData(backtestId);

        try {
            Strategy strategy = requireStrategy(backtest.getStrategyId());
            List<NormalizedHolding> holdings = loadHoldings(backtest);
            Map<Long, Fund> funds = loadFunds(holdings);
            Map<Long, TreeMap<LocalDate, BigDecimal>> navMap = loadFundNavs(holdings, backtest.getStartDate(), backtest.getEndDate());
            BacktestComputation computation = computeBacktest(backtest, holdings, navMap, funds);

            persistNavs(backtest, computation.points());
            persistTrades(backtest, computation.trades(), funds);
            persistHoldings(backtest, computation.snapshots(), funds);
            persistAssetSnapshots(backtest, computation.assetSnapshots());

            StrategyBacktestResult result = buildResult(backtest, computation);
            strategyBacktestResultMapper.insert(result);

            backtest.setAnnualReturn(result.getAnnualReturn());
            backtest.setMaxDrawdown(result.getMaxDrawdown());
            backtest.setVolatility(result.getAnnualVolatility());
            backtest.setSharpeRatio(result.getSharpeRatio());
            backtest.setStatus("SUCCESS");
            backtest.setProgress(100);
            backtest.setCurrentStep("回测完成");
            backtest.setErrorMessage(null);
            backtest.setFinishedAt(LocalDateTime.now());
            strategyBacktestMapper.updateById(backtest);
            return getBacktest(backtestId);
        } catch (RuntimeException ex) {
            backtest.setStatus("FAILED");
            backtest.setProgress(100);
            backtest.setCurrentStep("执行失败");
            backtest.setErrorMessage(ex.getMessage());
            backtest.setFinishedAt(LocalDateTime.now());
            strategyBacktestMapper.updateById(backtest);
            throw ex;
        }
    }

    @Override
    public StrategyBacktestStatusResponse getBacktestStatus(Long backtestId) {
        return toStatusResponse(requireBacktest(backtestId));
    }

    @Override
    public List<StrategyBacktestNavResponse> listBacktestNav(Long backtestId, LocalDate startDate, LocalDate endDate) {
        requireBacktest(backtestId);
        LambdaQueryWrapper<StrategyBacktestNav> wrapper = new LambdaQueryWrapper<StrategyBacktestNav>()
                .eq(StrategyBacktestNav::getBacktestId, backtestId)
                .orderByAsc(StrategyBacktestNav::getNavDate);
        if (startDate != null) {
            wrapper.ge(StrategyBacktestNav::getNavDate, startDate);
        }
        if (endDate != null) {
            wrapper.le(StrategyBacktestNav::getNavDate, endDate);
        }
        return strategyBacktestNavMapper.selectList(wrapper).stream()
                .map(this::toNavResponse)
                .toList();
    }

    @Override
    public StrategyBacktestMetricsResponse getBacktestMetrics(Long backtestId) {
        return getBacktestResult(backtestId);
    }

    @Override
    public StrategyBacktestMetricsResponse getBacktestResult(Long backtestId) {
        StrategyBacktest backtest = requireBacktest(backtestId);
        StrategyBacktestResult result = strategyBacktestResultMapper.selectOne(new LambdaQueryWrapper<StrategyBacktestResult>()
                .eq(StrategyBacktestResult::getBacktestId, backtestId));
        if (result == null) {
            StrategyBacktestMetricsResponse response = new StrategyBacktestMetricsResponse();
            Strategy strategy = strategyMapper.selectById(backtest.getStrategyId());
            response.setBacktestId(backtest.getId());
            response.setStrategyId(backtest.getStrategyId());
            response.setStrategyName(strategy == null ? null : strategy.getStrategyName());
            response.setBacktestName(backtest.getBacktestName());
            response.setStartDate(backtest.getStartDate());
            response.setEndDate(backtest.getEndDate());
            response.setAnnualReturn(backtest.getAnnualReturn());
            response.setMaxDrawdown(backtest.getMaxDrawdown());
            response.setVolatility(backtest.getVolatility());
            response.setAnnualVolatility(backtest.getVolatility());
            response.setSharpeRatio(backtest.getSharpeRatio());
            response.setDescription(backtest.getDescription());
            return response;
        }
        return toMetricResponse(backtest, result);
    }

    @Override
    public List<StrategyBacktestHoldingResponse> listBacktestHoldings(Long backtestId, LocalDate snapshotDate) {
        requireBacktest(backtestId);
        LambdaQueryWrapper<StrategyBacktestHolding> wrapper = new LambdaQueryWrapper<StrategyBacktestHolding>()
                .eq(StrategyBacktestHolding::getBacktestId, backtestId)
                .orderByDesc(StrategyBacktestHolding::getSnapshotDate)
                .orderByAsc(StrategyBacktestHolding::getSortNo)
                .orderByAsc(StrategyBacktestHolding::getId);
        if (snapshotDate != null) {
            wrapper.eq(StrategyBacktestHolding::getSnapshotDate, snapshotDate);
        }
        return strategyBacktestHoldingMapper.selectList(wrapper).stream()
                .map(this::toHoldingResponse)
                .toList();
    }

    @Override
    public List<StrategyBacktestTradeResponse> listBacktestTrades(Long backtestId) {
        requireBacktest(backtestId);
        return strategyBacktestTradeMapper.selectList(new LambdaQueryWrapper<StrategyBacktestTrade>()
                        .eq(StrategyBacktestTrade::getBacktestId, backtestId)
                        .orderByAsc(StrategyBacktestTrade::getTradeDate)
                        .orderByAsc(StrategyBacktestTrade::getId))
                .stream()
                .map(this::toTradeResponse)
                .toList();
    }

    @Override
    public List<StrategyBacktestAssetAllocationResponse> listBacktestAssetAllocation(Long backtestId) {
        requireBacktest(backtestId);
        return strategyBacktestAssetSnapshotMapper.selectList(new LambdaQueryWrapper<StrategyBacktestAssetSnapshot>()
                        .eq(StrategyBacktestAssetSnapshot::getBacktestId, backtestId)
                        .orderByDesc(StrategyBacktestAssetSnapshot::getSnapshotDate)
                        .orderByAsc(StrategyBacktestAssetSnapshot::getSortNo)
                        .orderByAsc(StrategyBacktestAssetSnapshot::getId))
                .stream()
                .map(this::toAssetResponse)
                .toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public StrategyBacktestResponse retryBacktest(Long backtestId) {
        StrategyBacktest backtest = requireBacktest(backtestId);
        if (!"FAILED".equalsIgnoreCase(backtest.getStatus())) {
            throw new BusinessException(400, "仅失败任务支持重试");
        }
        backtest.setStatus("PENDING");
        backtest.setProgress(0);
        backtest.setCurrentStep("等待重试");
        backtest.setErrorMessage(null);
        strategyBacktestMapper.updateById(backtest);
        return executeBacktest(backtestId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public StrategyBacktestStatusResponse cancelBacktest(Long backtestId) {
        StrategyBacktest backtest = requireBacktest(backtestId);
        if ("SUCCESS".equalsIgnoreCase(backtest.getStatus())) {
            throw new BusinessException(400, "已完成任务不能取消");
        }
        backtest.setStatus("CANCELLED");
        backtest.setProgress(100);
        backtest.setCurrentStep("已取消");
        backtest.setFinishedAt(LocalDateTime.now());
        strategyBacktestMapper.updateById(backtest);
        return toStatusResponse(backtest);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public StrategyBacktestResponse copyBacktest(Long backtestId) {
        StrategyBacktest source = requireBacktest(backtestId);
        StrategyBacktestCreateRequest request = new StrategyBacktestCreateRequest();
        request.setStrategyId(source.getStrategyId());
        request.setBacktestName(source.getBacktestName() + " 复制");
        request.setStartDate(source.getStartDate());
        request.setEndDate(source.getEndDate());
        request.setInitialAmount(source.getInitialAmount());
        request.setBenchmarkType(source.getBenchmarkType());
        request.setRebalanceCycle(source.getRebalanceCycle());
        request.setEnableRebalance(source.getEnableRebalance() == null || source.getEnableRebalance() == 1);
        request.setBuyFeeRate(source.getBuyFeeRate());
        request.setSellFeeRate(source.getSellFeeRate());
        request.setManagementFeeRate(source.getManagementFeeRate());
        request.setSlippageRate(source.getSlippageRate());
        request.setRiskFreeRate(source.getRiskFreeRate());
        request.setMissingNavMethod(source.getMissingNavMethod());
        request.setMinFundCount(source.getMinFundCount());
        request.setInitialBuildDay(source.getInitialBuildDay());
        request.setDescription("由历史回测参数复制生成。");
        request.setExecuteNow(false);
        return createBacktest(source.getStrategyId(), request);
    }

    @Override
    public StrategyBacktestCompareResponse compareBacktests(StrategyBacktestCompareRequest request) {
        List<Long> ids = request.getBacktestIds().stream()
                .filter(Objects::nonNull)
                .distinct()
                .limit(6)
                .toList();
        if (ids.size() < 2) {
            throw new BusinessException(400, "至少选择两个回测任务进行比较");
        }
        StrategyBacktestCompareResponse response = new StrategyBacktestCompareResponse();
        for (Long id : ids) {
            StrategyBacktestResponse detail = getBacktest(id);
            response.getBacktests().add(detail);
            response.getMetrics().add(getBacktestResult(id));
            StrategyBacktestCompareResponse.CompareNavSeries series = new StrategyBacktestCompareResponse.CompareNavSeries();
            series.setBacktestId(id);
            series.setBacktestName(detail.getBacktestName());
            series.setPoints(listBacktestNav(id, null, null));
            response.getNavSeries().add(series);
        }
        return response;
    }

    private void markRunning(StrategyBacktest backtest) {
        backtest.setStatus("RUNNING");
        backtest.setProgress(5);
        backtest.setCurrentStep("校验历史净值");
        backtest.setErrorMessage(null);
        backtest.setStartedAt(LocalDateTime.now());
        backtest.setFinishedAt(null);
        strategyBacktestMapper.updateById(backtest);
    }

    private void clearBacktestData(Long backtestId) {
        strategyBacktestResultMapper.delete(new LambdaQueryWrapper<StrategyBacktestResult>()
                .eq(StrategyBacktestResult::getBacktestId, backtestId));
        strategyBacktestNavMapper.delete(new LambdaQueryWrapper<StrategyBacktestNav>()
                .eq(StrategyBacktestNav::getBacktestId, backtestId));
        strategyBacktestHoldingMapper.delete(new LambdaQueryWrapper<StrategyBacktestHolding>()
                .eq(StrategyBacktestHolding::getBacktestId, backtestId));
        strategyBacktestTradeMapper.delete(new LambdaQueryWrapper<StrategyBacktestTrade>()
                .eq(StrategyBacktestTrade::getBacktestId, backtestId));
        strategyBacktestAssetSnapshotMapper.delete(new LambdaQueryWrapper<StrategyBacktestAssetSnapshot>()
                .eq(StrategyBacktestAssetSnapshot::getBacktestId, backtestId));
    }

    private List<NormalizedHolding> loadHoldings(StrategyBacktest backtest) {
        List<StrategyHolding> rawHoldings = strategyHoldingMapper.selectList(new LambdaQueryWrapper<StrategyHolding>()
                .eq(StrategyHolding::getStrategyId, backtest.getStrategyId())
                .orderByAsc(StrategyHolding::getSortNo)
                .orderByAsc(StrategyHolding::getId));
        if (CollectionUtils.isEmpty(rawHoldings)) {
            throw new BusinessException(400, "策略成分基金不能为空");
        }
        if (rawHoldings.size() < defaultInt(backtest.getMinFundCount(), 2)) {
            throw new BusinessException(400, "策略成分基金数量不足");
        }

        BigDecimal sum = rawHoldings.stream()
                .map(StrategyHolding::getTargetWeight)
                .filter(Objects::nonNull)
                .map(this::normalizeWeightValue)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (sum.compareTo(BigDecimal.ZERO) <= 0 || sum.subtract(BigDecimal.ONE).abs().compareTo(WEIGHT_TOLERANCE) > 0) {
            throw new BusinessException(400, "策略成分基金目标权重合计需接近100%");
        }
        return rawHoldings.stream()
                .map(holding -> new NormalizedHolding(
                        holding.getId(),
                        holding.getFundId(),
                        normalizeWeightValue(holding.getTargetWeight()).divide(sum, 12, RoundingMode.HALF_UP),
                        defaultInt(holding.getSortNo(), 0)))
                .toList();
    }

    private Map<Long, Fund> loadFunds(List<NormalizedHolding> holdings) {
        List<Long> fundIds = holdings.stream().map(NormalizedHolding::fundId).distinct().toList();
        Map<Long, Fund> funds = fundMapper.selectBatchIds(fundIds).stream()
                .collect(Collectors.toMap(Fund::getId, fund -> fund));
        for (Long fundId : fundIds) {
            if (!funds.containsKey(fundId)) {
                throw new BusinessException(400, "策略成分基金不存在，fundId=" + fundId);
            }
        }
        return funds;
    }

    private Map<Long, TreeMap<LocalDate, BigDecimal>> loadFundNavs(List<NormalizedHolding> holdings,
                                                                   LocalDate startDate,
                                                                   LocalDate endDate) {
        List<Long> fundIds = holdings.stream().map(NormalizedHolding::fundId).distinct().toList();
        List<FundNav> navs = fundNavMapper.selectList(new LambdaQueryWrapper<FundNav>()
                .in(FundNav::getFundId, fundIds)
                .between(FundNav::getNavDate, startDate.atStartOfDay(), endDate.atTime(23, 59, 59))
                .gt(FundNav::getNav, BigDecimal.ZERO)
                .orderByAsc(FundNav::getNavDate));
        Map<Long, TreeMap<LocalDate, BigDecimal>> grouped = navs.stream()
                .collect(Collectors.groupingBy(FundNav::getFundId,
                        Collectors.toMap(nav -> nav.getNavDate().toLocalDate(), FundNav::getNav,
                                (left, right) -> right, TreeMap::new)));
        for (Long fundId : fundIds) {
            TreeMap<LocalDate, BigDecimal> fundNavs = grouped.get(fundId);
            if (fundNavs == null || fundNavs.size() < 2) {
                throw new BusinessException(400, "本地基金净值不足，fundId=" + fundId);
            }
        }
        return grouped;
    }

    private BacktestComputation computeBacktest(StrategyBacktest backtest,
                                                List<NormalizedHolding> holdings,
                                                Map<Long, TreeMap<LocalDate, BigDecimal>> navMap, Map<Long,Fund> funds) {
        List<LocalDate> dates = navMap.values().stream().flatMap(series -> series.keySet().stream()).distinct().sorted().toList();
        if (dates.size() < 30) {
            throw new BusinessException(400, "回测区间至少需要30个交易日");
        }

        String missingMethod = normalizeMissingMethod(backtest.getMissingNavMethod());
        List<NormalizedHolding> activeHoldings = new ArrayList<>(holdings);
        if ("EXCLUDE_FUND".equals(missingMethod)) {
            activeHoldings = activeHoldings.stream()
                    .filter(holding -> navMap.get(holding.fundId()).keySet().containsAll(dates))
                    .toList();
            if (activeHoldings.size() < defaultInt(backtest.getMinFundCount(), 2)) {
                throw new BusinessException(400, "排除缺失净值后基金数量不足");
            }
            BigDecimal sum = activeHoldings.stream().map(NormalizedHolding::targetWeight).reduce(BigDecimal.ZERO, BigDecimal::add);
            activeHoldings = activeHoldings.stream()
                    .map(holding -> new NormalizedHolding(holding.holdingId(), holding.fundId(),
                            holding.targetWeight().divide(sum, 12, RoundingMode.HALF_UP), holding.sortNo()))
                    .toList();
        }

        Map<Long, BigDecimal> shares = new HashMap<>();
        BigDecimal cash = BigDecimal.ZERO;
        List<BacktestTradeEvent> trades = new ArrayList<>();
        BigDecimal totalFees = BigDecimal.ZERO;

        LocalDate firstDate = dates.get(0);
        if ("SKIP_DATE".equals(missingMethod) || "FORWARD_FILL".equals(missingMethod)) {
            final var selected=activeHoldings;
            firstDate=dates.stream().filter(d->selected.stream().allMatch(h->navMap.get(h.fundId()).containsKey(d)))
                .findFirst().orElseThrow(()->new BusinessException(400,"缺少共同建仓日"));
        }
        Map<LocalDate, BigDecimal> benchmark=benchmarkSeries(backtest.getBenchmarkType(),firstDate,dates);
        int firstIndex=dates.indexOf(firstDate);
        Map<Long, BigDecimal> firstPrices = resolvePrices(activeHoldings, navMap, firstDate, missingMethod, false);
        for (NormalizedHolding holding : activeHoldings) {
            BigDecimal price = firstPrices.get(holding.fundId());
            BigDecimal grossAmount = backtest.getInitialAmount().multiply(holding.targetWeight());
            BigDecimal fee = grossAmount.multiply(backtest.getBuyFeeRate().add(backtest.getSlippageRate()));
            BigDecimal units = grossAmount.subtract(fee).divide(price, 12, RoundingMode.HALF_UP);
            shares.put(holding.fundId(), units);
            totalFees = totalFees.add(fee);
            trades.add(new BacktestTradeEvent(firstDate, holding.fundId(), "INITIAL_BUY", "初始建仓", price,
                    BigDecimal.ZERO, holding.targetWeight(), holding.targetWeight(), grossAmount, units, fee,
                    grossAmount.multiply(backtest.getSlippageRate()), holding.targetWeight()));
        }

        List<BacktestPoint> points = new ArrayList<>();
        List<HoldingSnapshotBundle> holdingSnapshots = new ArrayList<>();
        List<StrategyBacktestAssetSnapshot> assetSnapshots = new ArrayList<>();
        BigDecimal previousNav = null;
        BigDecimal peakNav = BigDecimal.ZERO;
        BigDecimal turnoverAmount = trades.stream().map(BacktestTradeEvent::tradeAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        int rebalanceCount = 0;
        LocalDate lastRebalanceDate = firstDate;

        for (int index = firstIndex; index < dates.size(); index++) {
            LocalDate date = dates.get(index);
            Map<Long, BigDecimal> prices = resolvePrices(activeHoldings, navMap, date, missingMethod, true);
            if (prices.isEmpty()) {
                continue;
            }

            BigDecimal totalAsset = calculateTotalAsset(activeHoldings, shares, prices, cash);
            boolean rebalanced = false;
            if (index > firstIndex && shouldRebalance(backtest, date, lastRebalanceDate)) {
                RebalanceResult rebalanceResult = rebalance(backtest, activeHoldings, shares, prices, totalAsset, date);
                cash = cash.add(rebalanceResult.cashDelta());
                totalFees = totalFees.add(rebalanceResult.fees());
                turnoverAmount = turnoverAmount.add(rebalanceResult.turnoverAmount());
                trades.addAll(rebalanceResult.trades());
                totalAsset = calculateTotalAsset(activeHoldings, shares, prices, cash);
                lastRebalanceDate = date;
                rebalanceCount++;
                rebalanced = true;
            }

            BigDecimal navValue = totalAsset.divide(backtest.getInitialAmount(), 12, RoundingMode.HALF_UP);
            BigDecimal dailyReturn = previousNav == null || previousNav.compareTo(BigDecimal.ZERO) == 0
                    ? BigDecimal.ZERO
                    : navValue.divide(previousNav, 12, RoundingMode.HALF_UP).subtract(BigDecimal.ONE);
            if (navValue.compareTo(peakNav) > 0) {
                peakNav = navValue;
            }
            BigDecimal drawdown = peakNav.compareTo(BigDecimal.ZERO) == 0
                    ? BigDecimal.ZERO
                    : navValue.divide(peakNav, 12, RoundingMode.HALF_UP).subtract(BigDecimal.ONE);
            BigDecimal benchmarkNav = benchmark.get(date);
            points.add(new BacktestPoint(date, scale6(navValue), scale6(navValue.subtract(BigDecimal.ONE)),
                    scale6(benchmarkNav), scale6(benchmarkNav.subtract(BigDecimal.ONE)), scale6(dailyReturn),
                    scale6(drawdown), cash.setScale(2, RoundingMode.HALF_UP), totalAsset.setScale(2, RoundingMode.HALF_UP)));
            previousNav = navValue;

            if (index == firstIndex || index == dates.size() - 1 || (index-firstIndex) % 15 == 0 || rebalanced) {
                var bundle=buildHoldingSnapshot(date, activeHoldings, shares, prices, totalAsset);
                holdingSnapshots.add(bundle);
                assetSnapshots.addAll(buildAssetSnapshots(backtest, date, totalAsset, bundle, funds));
            }
        }

        if (points.size() < 30) {
            throw new BusinessException(400, "可用历史净值不足，无法生成有效回测曲线");
        }
        return new BacktestComputation(points, trades, holdingSnapshots, assetSnapshots, rebalanceCount, totalFees, turnoverAmount);
    }

    private Map<Long, BigDecimal> resolvePrices(List<NormalizedHolding> holdings,
                                                Map<Long, TreeMap<LocalDate, BigDecimal>> navMap,
                                                LocalDate date,
                                                String missingMethod,
                                                boolean allowSkip) {
        Map<Long, BigDecimal> prices = new LinkedHashMap<>();
        for (NormalizedHolding holding : holdings) {
            TreeMap<LocalDate, BigDecimal> fundNavs = navMap.get(holding.fundId());
            Map.Entry<LocalDate, BigDecimal> entry = fundNavs.floorEntry(date);
            boolean exactMissing = entry == null || !entry.getKey().equals(date);
            if (entry == null) {
                if ("SKIP_DATE".equals(missingMethod) && allowSkip) {
                    return Map.of();
                }
                throw new BusinessException(400, "本地基金净值缺失，fundId=" + holding.fundId() + ", date=" + date);
            }
            if (exactMissing && "FAIL".equals(missingMethod)) {
                throw new BusinessException(400, "本地基金净值缺失，fundId=" + holding.fundId() + ", date=" + date);
            }
            if (exactMissing && "SKIP_DATE".equals(missingMethod) && allowSkip) {
                return Map.of();
            }
            prices.put(holding.fundId(), entry.getValue());
        }
        return prices;
    }

    private RebalanceResult rebalance(StrategyBacktest backtest,
                                      List<NormalizedHolding> holdings,
                                      Map<Long, BigDecimal> shares,
                                      Map<Long, BigDecimal> prices,
                                      BigDecimal totalAsset,
                                      LocalDate date) {
        BigDecimal cashDelta = BigDecimal.ZERO;
        BigDecimal feeTotal = BigDecimal.ZERO;
        BigDecimal turnoverAmount = BigDecimal.ZERO;
        List<BacktestTradeEvent> trades = new ArrayList<>();
        for (NormalizedHolding holding : holdings) {
            BigDecimal price = prices.get(holding.fundId());
            BigDecimal beforeValue = shares.getOrDefault(holding.fundId(), BigDecimal.ZERO).multiply(price);
            BigDecimal beforeWeight = beforeValue.divide(totalAsset, 12, RoundingMode.HALF_UP);
            BigDecimal targetValue = totalAsset.multiply(holding.targetWeight());
            BigDecimal diff = targetValue.subtract(beforeValue);
            if (diff.abs().compareTo(new BigDecimal("1.00")) < 0) {
                continue;
            }
            boolean buy = diff.compareTo(BigDecimal.ZERO) > 0;
            BigDecimal gross = diff.abs();
            BigDecimal rate = (buy ? backtest.getBuyFeeRate() : backtest.getSellFeeRate()).add(backtest.getSlippageRate());
            BigDecimal fee = gross.multiply(rate);
            BigDecimal slippage = gross.multiply(backtest.getSlippageRate());
            BigDecimal units = gross.subtract(fee).divide(price, 12, RoundingMode.HALF_UP);
            if (buy) {
                shares.put(holding.fundId(), shares.getOrDefault(holding.fundId(), BigDecimal.ZERO).add(units));
                cashDelta = cashDelta.subtract(gross);
            } else {
                BigDecimal currentUnits = shares.getOrDefault(holding.fundId(), BigDecimal.ZERO);
                BigDecimal sellUnits = gross.divide(price, 12, RoundingMode.HALF_UP).min(currentUnits);
                shares.put(holding.fundId(), currentUnits.subtract(sellUnits));
                units = sellUnits;
                cashDelta = cashDelta.add(gross.subtract(fee));
            }
            feeTotal = feeTotal.add(fee);
            turnoverAmount = turnoverAmount.add(gross);
            trades.add(new BacktestTradeEvent(date, holding.fundId(), buy ? "REBALANCE_BUY" : "REBALANCE_SELL",
                    "周期再平衡", price, beforeWeight, holding.targetWeight(), holding.targetWeight(),
                    gross, units, fee, slippage, gross.divide(totalAsset, 12, RoundingMode.HALF_UP)));
        }
        return new RebalanceResult(cashDelta, feeTotal, turnoverAmount, trades);
    }

    private boolean shouldRebalance(StrategyBacktest backtest, LocalDate date, LocalDate lastRebalanceDate) {
        if (backtest.getEnableRebalance() == null || backtest.getEnableRebalance() == 0) {
            return false;
        }
        String cycle = normalizeCycle(backtest.getRebalanceCycle());
        if ("NONE".equals(cycle)) {
            return false;
        }
        long days = ChronoUnit.DAYS.between(lastRebalanceDate, date);
        return switch (cycle) {
            case "WEEKLY" -> days >= 7;
            case "MONTHLY" -> days >= 30;
            case "QUARTERLY" -> days >= 90;
            case "SEMI_ANNUAL" -> days >= 182;
            case "ANNUAL" -> days >= 365;
            default -> false;
        };
    }

    private BigDecimal calculateTotalAsset(List<NormalizedHolding> holdings,
                                           Map<Long, BigDecimal> shares,
                                           Map<Long, BigDecimal> prices,
                                           BigDecimal cash) {
        BigDecimal value = cash;
        for (NormalizedHolding holding : holdings) {
            value = value.add(shares.getOrDefault(holding.fundId(), BigDecimal.ZERO).multiply(prices.get(holding.fundId())));
        }
        return value.max(new BigDecimal("0.01"));
    }

    private HoldingSnapshotBundle buildHoldingSnapshot(LocalDate date,
                                                       List<NormalizedHolding> holdings,
                                                       Map<Long, BigDecimal> shares,
                                                       Map<Long, BigDecimal> prices,
                                                       BigDecimal totalAsset) {
        List<HoldingSnapshot> snapshots = new ArrayList<>();
        for (NormalizedHolding holding : holdings) {
            BigDecimal price = prices.get(holding.fundId());
            BigDecimal units = shares.getOrDefault(holding.fundId(), BigDecimal.ZERO);
            BigDecimal marketValue = units.multiply(price);
            BigDecimal weight = marketValue.divide(totalAsset, 12, RoundingMode.HALF_UP);
            BigDecimal costAmount = totalAsset.multiply(holding.targetWeight());
            snapshots.add(new HoldingSnapshot(date, holding.fundId(), units, price, marketValue, weight,
                    holding.targetWeight(), weight.subtract(holding.targetWeight()), costAmount, marketValue.subtract(costAmount), holding.sortNo()));
        }
        return new HoldingSnapshotBundle(date, snapshots);
    }

    private List<StrategyBacktestAssetSnapshot> buildAssetSnapshots(StrategyBacktest backtest,
                                                                    LocalDate date,
                                                                    BigDecimal totalAsset,
                                                                    HoldingSnapshotBundle bundle, Map<Long,Fund> funds) {
        List<StrategyAssetAllocation> allocations = strategyAssetAllocationMapper.selectList(new LambdaQueryWrapper<StrategyAssetAllocation>()
                .eq(StrategyAssetAllocation::getStrategyId, backtest.getStrategyId())
                .orderByAsc(StrategyAssetAllocation::getSortNo)
                .orderByAsc(StrategyAssetAllocation::getId));
        Map<String,BigDecimal> targets=new LinkedHashMap<>(), actuals=new LinkedHashMap<>();
        for (var a:allocations) {
            String key="BOND".equals(a.getAssetType()) ? "FIXED_INCOME" : a.getAssetType();
            targets.merge(key,normalizeWeightValue(a.getTargetRatio()),BigDecimal::add);
        }
        for (var position:bundle.snapshots()) {
            String key=com.unified.flow.FlowBook.assetClass(funds.get(position.fundId()).getFundType());
            actuals.merge(key,position.weight(),BigDecimal::add);
            if (allocations.isEmpty()) targets.merge(key,position.targetWeight(),BigDecimal::add);
            else targets.putIfAbsent(key,BigDecimal.ZERO);
        }
        var sum=targets.values().stream().reduce(BigDecimal.ZERO,BigDecimal::add);
        List<StrategyBacktestAssetSnapshot> snapshots = new ArrayList<>();
        for (var allocation:targets.entrySet()) {
            String type=allocation.getKey();
            BigDecimal target=sum.signum()>0 ? allocation.getValue().divide(sum,12,RoundingMode.HALF_UP) : BigDecimal.ZERO;
            BigDecimal actual=actuals.getOrDefault(type,BigDecimal.ZERO);
            var snapshot=new StrategyBacktestAssetSnapshot();
            snapshot.setBacktestId(backtest.getId());
            snapshot.setSnapshotDate(date);
            snapshot.setAssetType(type);
            snapshot.setAssetName(assetName(type));
            snapshot.setTargetRatio(scale6(target));
            snapshot.setActualRatio(scale6(actual));
            snapshot.setDeviation(scale6(actual.subtract(target)));
            snapshot.setMarketValue(totalAsset.multiply(actual).setScale(2,RoundingMode.HALF_UP));
            snapshot.setSortNo(snapshots.size()+1);
            snapshots.add(snapshot);
        }
        return snapshots;
    }

    private StrategyBacktestResult buildResult(StrategyBacktest backtest, BacktestComputation computation) {
        List<BacktestPoint> points = computation.points();
        BacktestPoint first = points.get(0);
        BacktestPoint last = points.get(points.size() - 1);
        List<BigDecimal> returns = points.stream().skip(1).map(BacktestPoint::dailyReturn).toList();
        BigDecimal cumulativeReturn = last.navValue().subtract(BigDecimal.ONE);
        long days = Math.max(1, ChronoUnit.DAYS.between(first.date(), last.date()));
        BigDecimal annualReturn = decimal(Math.pow(last.navValue().doubleValue(), 365.0 / days) - 1);
        BigDecimal monthlyReturn = decimal(Math.pow(last.navValue().doubleValue(), 30.0 / days) - 1);
        BigDecimal annualVolatility = volatility(returns, true);
        BigDecimal downsideVolatility = downsideVolatility(returns);
        BigDecimal maxDrawdown = points.stream().map(BacktestPoint::drawdown).min(Comparator.naturalOrder()).orElse(BigDecimal.ZERO);
        LocalDate maxDrawdownEnd = points.stream().min(Comparator.comparing(BacktestPoint::drawdown)).map(BacktestPoint::date).orElse(last.date());
        LocalDate maxDrawdownStart = points.stream()
                .filter(point -> !point.date().isAfter(maxDrawdownEnd))
                .max(Comparator.comparing(BacktestPoint::navValue))
                .map(BacktestPoint::date)
                .orElse(first.date());
        BigDecimal benchmarkReturn = last.benchmarkNav().divide(first.benchmarkNav(), 12, RoundingMode.HALF_UP).subtract(BigDecimal.ONE);
        BigDecimal excessReturn = cumulativeReturn.subtract(benchmarkReturn);
        BigDecimal sharpeRatio = ratio(annualReturn.subtract(backtest.getRiskFreeRate()), annualVolatility);
        BigDecimal sortinoRatio = ratio(annualReturn.subtract(backtest.getRiskFreeRate()), downsideVolatility);
        BigDecimal calmarRatio = ratio(annualReturn, maxDrawdown.abs());
        BigDecimal informationRatio = informationRatio(points);

        StrategyBacktestResult result = new StrategyBacktestResult();
        result.setBacktestId(backtest.getId());
        result.setCumulativeReturn(scale6(cumulativeReturn));
        result.setAnnualReturn(scale6(annualReturn));
        result.setMonthlyReturn(scale6(monthlyReturn));
        result.setReturn3m(scale6(periodReturn(points, 90)));
        result.setReturn6m(scale6(periodReturn(points, 180)));
        result.setReturn1y(scale6(periodReturn(points, 365)));
        result.setBenchmarkReturn(scale6(benchmarkReturn));
        result.setExcessReturn(scale6(excessReturn));
        result.setAnnualVolatility(scale6(annualVolatility));
        result.setDownsideVolatility(scale6(downsideVolatility));
        result.setMaxDrawdown(scale6(maxDrawdown));
        result.setMaxDrawdownStart(maxDrawdownStart);
        result.setMaxDrawdownEnd(maxDrawdownEnd);
        result.setVar95(scale6(var95(returns)));
        result.setSharpeRatio(scale6(sharpeRatio));
        result.setSortinoRatio(scale6(sortinoRatio));
        result.setCalmarRatio(scale6(calmarRatio));
        result.setInformationRatio(scale6(informationRatio));
        result.setRebalanceCount(computation.rebalanceCount());
        result.setTradeCount(computation.trades().size());
        result.setTotalFee(computation.totalFees().setScale(2, RoundingMode.HALF_UP));
        result.setTurnoverRate(scale6(computation.turnoverAmount().divide(backtest.getInitialAmount(), 12, RoundingMode.HALF_UP)));
        result.setWinRate(scale6(winRate(points)));
        result.setPositiveDayRatio(scale6(positiveDayRatio(returns)));
        result.setLongestUpDays(longestRun(returns, true));
        result.setLongestDownDays(longestRun(returns, false));
        result.setNavCount(points.size());
        result.setReportSummary("本回测结果基于历史数据和本地模拟规则，不代表未来收益。");
        return result;
    }

    private void persistNavs(StrategyBacktest backtest, List<BacktestPoint> points) {
        for (BacktestPoint point : points) {
            StrategyBacktestNav nav = new StrategyBacktestNav();
            nav.setBacktestId(backtest.getId());
            nav.setNavDate(point.date());
            nav.setNavValue(point.navValue());
            nav.setCumulativeReturn(point.cumulativeReturn());
            nav.setBenchmarkNav(point.benchmarkNav());
            nav.setBenchmarkReturn(point.benchmarkReturn());
            nav.setDailyReturn(point.dailyReturn());
            nav.setDrawdown(point.drawdown());
            nav.setCashAmount(point.cashAmount());
            nav.setTotalAsset(point.totalAsset());
            strategyBacktestNavMapper.insert(nav);
        }
    }

    private void persistTrades(StrategyBacktest backtest, List<BacktestTradeEvent> trades, Map<Long, Fund> funds) {
        int index = 1;
        for (BacktestTradeEvent event : trades) {
            Fund fund = funds.get(event.fundId());
            StrategyBacktestTrade trade = new StrategyBacktestTrade();
            trade.setBacktestId(backtest.getId());
            trade.setTradeNo(backtest.getBacktestNo() + "-T" + String.format("%03d", index++));
            trade.setTradeDate(event.tradeDate());
            trade.setFundId(event.fundId());
            trade.setFundCode(fund.getFundCode());
            trade.setFundName(fund.getFundName());
            trade.setTradeDirection(event.direction());
            trade.setTradeReason(event.reason());
            trade.setTradeNav(scale6(event.tradeNav()));
            trade.setBeforeWeight(scale6(event.beforeWeight()));
            trade.setTargetWeight(scale6(event.targetWeight()));
            trade.setAfterWeight(scale6(event.afterWeight()));
            trade.setTradeAmount(event.tradeAmount().setScale(2, RoundingMode.HALF_UP));
            trade.setTradeUnits(event.tradeUnits().setScale(6, RoundingMode.HALF_UP));
            trade.setFeeAmount(event.feeAmount().setScale(2, RoundingMode.HALF_UP));
            trade.setSlippageAmount(event.slippageAmount().setScale(2, RoundingMode.HALF_UP));
            trade.setTurnoverRate(scale6(event.turnoverRate()));
            strategyBacktestTradeMapper.insert(trade);
        }
    }

    private void persistHoldings(StrategyBacktest backtest, List<HoldingSnapshotBundle> bundles, Map<Long, Fund> funds) {
        Set<String> written = new HashSet<>();
        for (HoldingSnapshotBundle bundle : bundles) {
            for (HoldingSnapshot snapshot : bundle.snapshots()) {
                String key = bundle.date() + "-" + snapshot.fundId();
                if (!written.add(key)) {
                    continue;
                }
                Fund fund = funds.get(snapshot.fundId());
                StrategyBacktestHolding holding = new StrategyBacktestHolding();
                holding.setBacktestId(backtest.getId());
                holding.setSnapshotDate(bundle.date());
                holding.setFundId(snapshot.fundId());
                holding.setFundCode(fund.getFundCode());
                holding.setFundName(fund.getFundName());
                holding.setFundType(fund.getFundType());
                holding.setHoldingUnits(snapshot.units().setScale(6, RoundingMode.HALF_UP));
                holding.setNav(scale6(snapshot.nav()));
                holding.setMarketValue(snapshot.marketValue().setScale(2, RoundingMode.HALF_UP));
                holding.setWeight(scale6(snapshot.weight()));
                holding.setTargetWeight(scale6(snapshot.targetWeight()));
                holding.setDeviation(scale6(snapshot.deviation()));
                holding.setCostAmount(snapshot.costAmount().setScale(2, RoundingMode.HALF_UP));
                holding.setFloatingProfit(snapshot.floatingProfit().setScale(2, RoundingMode.HALF_UP));
                holding.setSortNo(snapshot.sortNo());
                strategyBacktestHoldingMapper.insert(holding);
            }
        }
    }

    private void persistAssetSnapshots(StrategyBacktest backtest, List<StrategyBacktestAssetSnapshot> snapshots) {
        Set<String> written = new HashSet<>();
        for (StrategyBacktestAssetSnapshot snapshot : snapshots) {
            snapshot.setBacktestId(backtest.getId());
            String key = snapshot.getSnapshotDate() + "-" + snapshot.getAssetType();
            if (written.add(key)) {
                strategyBacktestAssetSnapshotMapper.insert(snapshot);
            }
        }
    }

    private BigDecimal volatility(List<BigDecimal> returns, boolean annualize) {
        if (returns.isEmpty()) {
            return zero();
        }
        double mean = returns.stream().mapToDouble(BigDecimal::doubleValue).average().orElse(0D);
        double variance = returns.stream().mapToDouble(value -> Math.pow(value.doubleValue() - mean, 2)).average().orElse(0D);
        double value = Math.sqrt(variance);
        if (annualize) {
            value *= Math.sqrt(252);
        }
        return decimal(value);
    }

    private BigDecimal downsideVolatility(List<BigDecimal> returns) {
        List<BigDecimal> negatives = returns.stream().filter(value -> value.compareTo(BigDecimal.ZERO) < 0).toList();
        return volatility(negatives, true);
    }

    private BigDecimal periodReturn(List<BacktestPoint> points, int days) {
        BacktestPoint last = points.get(points.size() - 1);
        LocalDate threshold = last.date().minusDays(days);
        BacktestPoint base = points.stream()
                .filter(point -> !point.date().isBefore(threshold))
                .findFirst()
                .orElse(points.get(0));
        return last.navValue().divide(base.navValue(), 12, RoundingMode.HALF_UP).subtract(BigDecimal.ONE);
    }

    private BigDecimal var95(List<BigDecimal> returns) {
        if (returns.isEmpty()) {
            return zero();
        }
        List<BigDecimal> sorted = returns.stream().sorted().toList();
        int index = Math.max(0, (int) Math.floor(sorted.size() * 0.05) - 1);
        return sorted.get(index);
    }

    private BigDecimal winRate(List<BacktestPoint> points) {
        long total = points.stream().skip(1).count();
        if (total == 0) {
            return zero();
        }
        long wins = points.stream().skip(1)
                .filter(point -> point.dailyReturn().compareTo(BigDecimal.ZERO) > 0)
                .count();
        return BigDecimal.valueOf(wins).divide(BigDecimal.valueOf(total), 12, RoundingMode.HALF_UP);
    }

    private BigDecimal positiveDayRatio(List<BigDecimal> returns) {
        if (returns.isEmpty()) {
            return zero();
        }
        long positives = returns.stream().filter(value -> value.compareTo(BigDecimal.ZERO) > 0).count();
        return BigDecimal.valueOf(positives).divide(BigDecimal.valueOf(returns.size()), 12, RoundingMode.HALF_UP);
    }

    private int longestRun(List<BigDecimal> returns, boolean up) {
        int longest = 0;
        int current = 0;
        for (BigDecimal value : returns) {
            boolean match = up ? value.compareTo(BigDecimal.ZERO) > 0 : value.compareTo(BigDecimal.ZERO) < 0;
            if (match) {
                current++;
                longest = Math.max(longest, current);
            } else {
                current = 0;
            }
        }
        return longest;
    }

    private BigDecimal informationRatio(List<BacktestPoint> points) {
        List<BigDecimal> activeReturns = new ArrayList<>();
        BigDecimal previousBenchmark = null;
        for (BacktestPoint point : points) {
            if (previousBenchmark != null) {
                BigDecimal benchmarkDaily = point.benchmarkNav().divide(previousBenchmark, 12, RoundingMode.HALF_UP).subtract(BigDecimal.ONE);
                activeReturns.add(point.dailyReturn().subtract(benchmarkDaily));
            }
            previousBenchmark = point.benchmarkNav();
        }
        BigDecimal trackingError = volatility(activeReturns, true);
        if (trackingError.compareTo(BigDecimal.ZERO) == 0 || activeReturns.isEmpty()) {
            return zero();
        }
        double mean = activeReturns.stream().mapToDouble(BigDecimal::doubleValue).average().orElse(0D) * 252;
        return decimal(mean).divide(trackingError, 6, RoundingMode.HALF_UP);
    }

    // Daily equal-weight benchmark across the published sample. No invented non-trading dates.
    private Map<LocalDate,BigDecimal> benchmarkSeries(String type, LocalDate first, List<LocalDate> dates) {
        Map<LocalDate,BigDecimal> output=new HashMap<>();
        output.put(first,BigDecimal.ONE);
        if ("NONE".equals(type)) {
            dates.forEach(d->output.put(d,BigDecimal.ONE));
            return output;
        }
        String predicate=switch(type){
            case "EQUITY_BENCHMARK" -> " AND (f.fund_type LIKE '股票%' OR f.fund_type LIKE '指数型-股票%')";
            case "BOND_BENCHMARK" -> " AND f.fund_type LIKE '债券%'";
            case "BALANCED_BENCHMARK" -> "";
            default -> throw new BusinessException(400,"自定义基准缺少真实数据，请改选可用基金样本");
        };
        String sql="SELECT n.nav_date,AVG(n.daily_growth_rate) growth FROM ua_nav n JOIN ua_fund f ON f.id=n.fund_id "
                +"WHERE f.status=1 AND n.nav_date>? AND n.nav_date<=? AND n.daily_growth_rate IS NOT NULL "
                +predicate+" GROUP BY n.nav_date ORDER BY n.nav_date";
        BigDecimal level=BigDecimal.ONE;
        for(var row:marketDb.queryForList(sql,first,dates.get(dates.size()-1))) {
            LocalDate date=LocalDate.parse(row.get("nav_date").toString());
            BigDecimal growth=new BigDecimal(row.get("growth").toString()).movePointLeft(2);
            level=level.multiply(BigDecimal.ONE.add(growth)).setScale(14,RoundingMode.HALF_UP);
            output.put(date,level);
        }
        for(LocalDate date:dates) if(date.isAfter(first)&&!output.containsKey(date))
            throw new BusinessException(400,"比较基准在 "+date+" 缺少有效样本，请调整区间或改选其他基准");
        return output;
    }

    private Strategy requireStrategy(Long strategyId) {
        Strategy strategy = strategyMapper.selectById(strategyId);
        if (strategy == null) {
            throw new BusinessException(404, "策略不存在");
        }
        String type = String.valueOf(strategy.getStrategyType()).toUpperCase(Locale.ROOT);
        if (!type.contains("ASSET") && !type.contains("FOF")) {
            throw new BusinessException(400, "仅支持资产配置策略和FOF策略回测");
        }
        return strategy;
    }

    private StrategyBacktest requireBacktest(Long backtestId) {
        StrategyBacktest backtest = strategyBacktestMapper.selectById(backtestId);
        if (backtest == null) {
            throw new BusinessException(404, "回测任务不存在");
        }
        return backtest;
    }

    private void validateBacktestDates(LocalDate startDate, LocalDate endDate) {
        if (startDate == null || endDate == null) {
            throw new BusinessException(400, "回测日期不能为空");
        }
        if (endDate.isBefore(startDate)) {
            throw new BusinessException(400, "结束日期不能早于开始日期");
        }
        if (ChronoUnit.DAYS.between(startDate, endDate) < 30) {
            throw new BusinessException(400, "回测区间至少需要30个交易日");
        }
    }

    private StrategyBacktestStatusResponse toStatusResponse(StrategyBacktest backtest) {
        StrategyBacktestStatusResponse response = new StrategyBacktestStatusResponse();
        response.setBacktestId(backtest.getId());
        response.setStatus(backtest.getStatus());
        response.setProgress(backtest.getProgress());
        response.setCurrentStep(backtest.getCurrentStep());
        response.setErrorMessage(backtest.getErrorMessage());
        response.setStartedAt(backtest.getStartedAt());
        response.setFinishedAt(backtest.getFinishedAt());
        return response;
    }

    private StrategyBacktestNavResponse toNavResponse(StrategyBacktestNav nav) {
        StrategyBacktestNavResponse response = new StrategyBacktestNavResponse();
        response.setBacktestId(nav.getBacktestId());
        response.setNavDate(nav.getNavDate());
        response.setNavValue(nav.getNavValue());
        response.setCumulativeReturn(nav.getCumulativeReturn());
        response.setBenchmarkNav(nav.getBenchmarkNav());
        response.setBenchmarkReturn(nav.getBenchmarkReturn());
        response.setDailyReturn(nav.getDailyReturn());
        response.setDrawdown(nav.getDrawdown());
        response.setCashAmount(nav.getCashAmount());
        response.setTotalAsset(nav.getTotalAsset());
        return response;
    }

    private StrategyBacktestMetricsResponse toMetricResponse(StrategyBacktest backtest, StrategyBacktestResult result) {
        Strategy strategy = strategyMapper.selectById(backtest.getStrategyId());
        StrategyBacktestMetricsResponse response = new StrategyBacktestMetricsResponse();
        response.setBacktestId(backtest.getId());
        response.setStrategyId(backtest.getStrategyId());
        response.setStrategyName(strategy == null ? null : strategy.getStrategyName());
        response.setBacktestName(backtest.getBacktestName());
        response.setStartDate(backtest.getStartDate());
        response.setEndDate(backtest.getEndDate());
        response.setCumulativeReturn(result.getCumulativeReturn());
        response.setAnnualReturn(result.getAnnualReturn());
        response.setMonthlyReturn(result.getMonthlyReturn());
        response.setReturn3m(result.getReturn3m());
        response.setReturn6m(result.getReturn6m());
        response.setReturn1y(result.getReturn1y());
        response.setBenchmarkReturn(result.getBenchmarkReturn());
        response.setExcessReturn(result.getExcessReturn());
        response.setAnnualVolatility(result.getAnnualVolatility());
        response.setVolatility(result.getAnnualVolatility());
        response.setDownsideVolatility(result.getDownsideVolatility());
        response.setMaxDrawdown(result.getMaxDrawdown());
        response.setMaxDrawdownStart(result.getMaxDrawdownStart());
        response.setMaxDrawdownEnd(result.getMaxDrawdownEnd());
        response.setVar95(result.getVar95());
        response.setSharpeRatio(result.getSharpeRatio());
        response.setSortinoRatio(result.getSortinoRatio());
        response.setCalmarRatio(result.getCalmarRatio());
        response.setInformationRatio(result.getInformationRatio());
        response.setRebalanceCount(result.getRebalanceCount());
        response.setTradeCount(result.getTradeCount());
        response.setTotalFee(result.getTotalFee());
        response.setTurnoverRate(result.getTurnoverRate());
        response.setWinRate(result.getWinRate());
        response.setPositiveDayRatio(result.getPositiveDayRatio());
        response.setLongestUpDays(result.getLongestUpDays());
        response.setLongestDownDays(result.getLongestDownDays());
        response.setNavCount(result.getNavCount());
        response.setReportSummary(result.getReportSummary());
        response.setDescription(backtest.getDescription());
        return response;
    }

    private StrategyBacktestHoldingResponse toHoldingResponse(StrategyBacktestHolding holding) {
        StrategyBacktestHoldingResponse response = new StrategyBacktestHoldingResponse();
        response.setHoldingId(holding.getId());
        response.setBacktestId(holding.getBacktestId());
        response.setSnapshotDate(holding.getSnapshotDate());
        response.setFundId(holding.getFundId());
        response.setFundCode(holding.getFundCode());
        response.setFundName(holding.getFundName());
        response.setFundType(holding.getFundType());
        response.setHoldingUnits(holding.getHoldingUnits());
        response.setNav(holding.getNav());
        response.setMarketValue(holding.getMarketValue());
        response.setWeight(holding.getWeight());
        response.setTargetWeight(holding.getTargetWeight());
        response.setDeviation(holding.getDeviation());
        response.setCostAmount(holding.getCostAmount());
        response.setFloatingProfit(holding.getFloatingProfit());
        response.setSortNo(holding.getSortNo());
        return response;
    }

    private StrategyBacktestTradeResponse toTradeResponse(StrategyBacktestTrade trade) {
        StrategyBacktestTradeResponse response = new StrategyBacktestTradeResponse();
        response.setTradeId(trade.getId());
        response.setBacktestId(trade.getBacktestId());
        response.setTradeNo(trade.getTradeNo());
        response.setTradeDate(trade.getTradeDate());
        response.setFundId(trade.getFundId());
        response.setFundCode(trade.getFundCode());
        response.setFundName(trade.getFundName());
        response.setTradeDirection(trade.getTradeDirection());
        response.setTradeReason(trade.getTradeReason());
        response.setTradeNav(trade.getTradeNav());
        response.setBeforeWeight(trade.getBeforeWeight());
        response.setTargetWeight(trade.getTargetWeight());
        response.setAfterWeight(trade.getAfterWeight());
        response.setTradeAmount(trade.getTradeAmount());
        response.setTradeUnits(trade.getTradeUnits());
        response.setFeeAmount(trade.getFeeAmount());
        response.setSlippageAmount(trade.getSlippageAmount());
        response.setTurnoverRate(trade.getTurnoverRate());
        return response;
    }

    private StrategyBacktestAssetAllocationResponse toAssetResponse(StrategyBacktestAssetSnapshot snapshot) {
        StrategyBacktestAssetAllocationResponse response = new StrategyBacktestAssetAllocationResponse();
        response.setSnapshotId(snapshot.getId());
        response.setBacktestId(snapshot.getBacktestId());
        response.setSnapshotDate(snapshot.getSnapshotDate());
        response.setAssetType(snapshot.getAssetType());
        response.setAssetName(snapshot.getAssetName());
        response.setTargetRatio(snapshot.getTargetRatio());
        response.setActualRatio(snapshot.getActualRatio());
        response.setDeviation(snapshot.getDeviation());
        response.setMarketValue(snapshot.getMarketValue());
        response.setSortNo(snapshot.getSortNo());
        return response;
    }

    private String buildBacktestNo(Long strategyId) {
        return "BT" + LocalDateTime.now().format(BACKTEST_NO_FORMATTER) + String.format("%02d", strategyId % 100);
    }

    private String normalizeCycle(String value) {
        String normalized = trimToDefault(value, "MONTHLY").toUpperCase(Locale.ROOT);
        if ("YEARLY".equals(normalized)) {
            normalized = "ANNUAL";
        }
        Set<String> allowed = Set.of("NONE", "WEEKLY", "MONTHLY", "QUARTERLY", "SEMI_ANNUAL", "ANNUAL");
        return allowed.contains(normalized) ? normalized : "MONTHLY";
    }

    private String normalizeBenchmark(String value) {
        String normalized = trimToDefault(value, "BALANCED_BENCHMARK").toUpperCase(Locale.ROOT);
        if (normalized.contains("CSI") || normalized.contains("沪深") || normalized.contains("权益")) {
            throw new BusinessException(400,"本地无该指数的真实序列，请明确选择股票及股票指数基金日等权基准");
        }
        Set<String> allowed = Set.of("NONE", "EQUITY_BENCHMARK", "BALANCED_BENCHMARK", "BOND_BENCHMARK", "CUSTOM");
        if (!allowed.contains(normalized)) throw new BusinessException(400,"未知比较基准");
        return normalized;
    }

    private String normalizeMissingMethod(String value) {
        String normalized = trimToDefault(value, "FORWARD_FILL").toUpperCase(Locale.ROOT);
        Set<String> allowed = Set.of("FORWARD_FILL", "SKIP_DATE", "EXCLUDE_FUND", "FAIL");
        return allowed.contains(normalized) ? normalized : "FORWARD_FILL";
    }

    private BigDecimal normalizeWeightValue(BigDecimal value) {
        BigDecimal normalized = value == null ? BigDecimal.ZERO : value;
        if (normalized.abs().compareTo(BigDecimal.ONE) > 0) {
            normalized = normalized.divide(new BigDecimal("100"), 12, RoundingMode.HALF_UP);
        }
        return normalized;
    }

    private String assetName(String assetType) {
        return switch (String.valueOf(assetType).toUpperCase(Locale.ROOT)) {
            case "EQUITY", "STOCK" -> "权益类资产";
            case "BOND", "FIXED_INCOME" -> "固收类资产";
            case "CASH", "MONEY", "MONEY_MARKET" -> "现金管理";
            case "COMMODITY", "ALTERNATIVE" -> "商品及另类";
            case "OVERSEAS", "QDII" -> "海外资产";
            default -> "其他资产";
        };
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

    private String firstText(String... values) {
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value;
            }
        }
        return "";
    }

    private String trimToDefault(String value, String defaultValue) {
        return StringUtils.hasText(value) ? value.trim() : defaultValue;
    }

    private int defaultInt(Integer value, int defaultValue) {
        return value == null ? defaultValue : value;
    }

    private BigDecimal defaultAmount(BigDecimal value) {
        return value == null || value.compareTo(BigDecimal.ZERO) <= 0 ? DEFAULT_INITIAL_AMOUNT : value;
    }

    private BigDecimal defaultRate(BigDecimal value, BigDecimal defaultValue) {
        return value == null || value.compareTo(BigDecimal.ZERO) < 0 ? defaultValue : value;
    }

    private BigDecimal zero() {
        return BigDecimal.ZERO.setScale(6, RoundingMode.HALF_UP);
    }

    private BigDecimal scale6(BigDecimal value) {
        return (value == null ? BigDecimal.ZERO : value).setScale(6, RoundingMode.HALF_UP);
    }

    private BigDecimal decimal(double value) {
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            return zero();
        }
        return BigDecimal.valueOf(value).setScale(6, RoundingMode.HALF_UP);
    }

    private BigDecimal ratio(BigDecimal numerator, BigDecimal denominator) {
        if (denominator == null || denominator.abs().compareTo(new BigDecimal("0.000001")) < 0) {
            return zero();
        }
        return numerator.divide(denominator, 6, RoundingMode.HALF_UP);
    }

    private record NormalizedHolding(Long holdingId, Long fundId, BigDecimal targetWeight, Integer sortNo) {
    }

    private record BacktestPoint(LocalDate date,
                                 BigDecimal navValue,
                                 BigDecimal cumulativeReturn,
                                 BigDecimal benchmarkNav,
                                 BigDecimal benchmarkReturn,
                                 BigDecimal dailyReturn,
                                 BigDecimal drawdown,
                                 BigDecimal cashAmount,
                                 BigDecimal totalAsset) {
    }

    private record BacktestTradeEvent(LocalDate tradeDate,
                                      Long fundId,
                                      String direction,
                                      String reason,
                                      BigDecimal tradeNav,
                                      BigDecimal beforeWeight,
                                      BigDecimal targetWeight,
                                      BigDecimal afterWeight,
                                      BigDecimal tradeAmount,
                                      BigDecimal tradeUnits,
                                      BigDecimal feeAmount,
                                      BigDecimal slippageAmount,
                                      BigDecimal turnoverRate) {
    }

    private record RebalanceResult(BigDecimal cashDelta,
                                   BigDecimal fees,
                                   BigDecimal turnoverAmount,
                                   List<BacktestTradeEvent> trades) {
    }

    private record HoldingSnapshot(LocalDate date,
                                   Long fundId,
                                   BigDecimal units,
                                   BigDecimal nav,
                                   BigDecimal marketValue,
                                   BigDecimal weight,
                                   BigDecimal targetWeight,
                                   BigDecimal deviation,
                                   BigDecimal costAmount,
                                   BigDecimal floatingProfit,
                                   Integer sortNo) {
    }

    private record HoldingSnapshotBundle(LocalDate date, List<HoldingSnapshot> snapshots) {
    }

    private record BacktestComputation(List<BacktestPoint> points,
                                       List<BacktestTradeEvent> trades,
                                       List<HoldingSnapshotBundle> snapshots,
                                       List<StrategyBacktestAssetSnapshot> assetSnapshots,
                                       int rebalanceCount,
                                       BigDecimal totalFees,
                                       BigDecimal turnoverAmount) {
    }
}
