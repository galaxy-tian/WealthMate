package com.example.advisor.strategy.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.fund.entity.Fund;
import com.example.advisor.fund.mapper.FundMapper;
import com.example.advisor.strategy.dto.StrategyHoldingItemRequest;
import com.example.advisor.strategy.dto.StrategyHoldingResponse;
import com.example.advisor.strategy.dto.StrategyHoldingSaveRequest;
import com.example.advisor.strategy.entity.Strategy;
import com.example.advisor.strategy.entity.StrategyHolding;
import com.example.advisor.strategy.mapper.StrategyHoldingMapper;
import com.example.advisor.strategy.mapper.StrategyMapper;
import com.example.advisor.strategy.service.StrategyHoldingService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class StrategyHoldingServiceImpl implements StrategyHoldingService {

    private final StrategyHoldingMapper strategyHoldingMapper;
    private final StrategyMapper strategyMapper;
    private final FundMapper fundMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveHoldings(StrategyHoldingSaveRequest request) {
        if (request.getStrategyId() == null || request.getStrategyId() <= 0) {
            throw new BusinessException(400, "strategyId cannot be blank");
        }
        strategyMapper.checkAllocationEditable(request.getStrategyId());
        Strategy strategy = strategyMapper.selectById(request.getStrategyId());
        if (strategy == null) {
            throw new BusinessException(404, "策略不存在");
        }
        if ("ARCHIVED".equalsIgnoreCase(strategy.getStatus())) {
            throw new BusinessException(400, "archived strategy cannot modify holdings");
        }
        if (CollectionUtils.isEmpty(request.getHoldings())) {
            throw new BusinessException(400, "holdings cannot be empty");
        }

        var units=StrategyWeights.holdings(request.getHoldings());
        BigDecimal totalWeight = BigDecimal.ZERO;
        List<Long> fundIds = new ArrayList<>();
        for (StrategyHoldingItemRequest holding : request.getHoldings()) {
            if (holding.getFundId() == null || holding.getFundId() <= 0) {
                throw new BusinessException(400, "fundId cannot be blank");
            }
            if (holding.getTargetWeight() == null || holding.getTargetWeight().compareTo(BigDecimal.ZERO) <= 0) {
                throw new BusinessException(400, "targetWeight must be greater than 0");
            }
            if (units.percent(holding.getTargetWeight()).compareTo(BigDecimal.valueOf(30)) > 0) {
                throw new BusinessException(400, "单只基金权重不能超过30%");
            }
            totalWeight = totalWeight.add(holding.getTargetWeight());
            fundIds.add(holding.getFundId());
        }
        if (fundIds.stream().distinct().count() != fundIds.size()) {
            throw new BusinessException(400, "同一基金不能重复加入策略");
        }
        boolean percentInput = totalWeight.compareTo(BigDecimal.valueOf(99.99)) >= 0
                && totalWeight.compareTo(BigDecimal.valueOf(100.01)) <= 0;
        boolean ratioInput = totalWeight.compareTo(new BigDecimal("0.9999")) >= 0
                && totalWeight.compareTo(new BigDecimal("1.0001")) <= 0;
        if (!percentInput && !ratioInput) {
            throw new BusinessException(400, "基金权重合计必须等于100%");
        }

        validateFundsExist(fundIds);

        strategyHoldingMapper.delete(new LambdaQueryWrapper<StrategyHolding>()
                .eq(StrategyHolding::getStrategyId, request.getStrategyId()));

        List<StrategyHolding> holdings = new ArrayList<>(request.getHoldings().size());
        for (StrategyHoldingItemRequest requestItem : request.getHoldings()) {
            StrategyHolding holding = new StrategyHolding();
            holding.setStrategyId(request.getStrategyId());
            holding.setFundId(requestItem.getFundId());
            holding.setTargetWeight(units.ratio(requestItem.getTargetWeight()));
            holding.setLowerLimit(units.ratio(requestItem.getLowerLimit()));
            holding.setUpperLimit(units.ratio(requestItem.getUpperLimit()));
            holding.setRoleType(normalizeRole(requestItem.getRoleType()));
            holding.setSelectionReason(requestItem.getSelectionReason());
            holding.setFactorScore(requestItem.getFactorScore());
            holding.setSortNo(requestItem.getSortNo());
            holdings.add(holding);
        }
        int insertCount = strategyHoldingMapper.batchInsert(holdings);
        if (insertCount != holdings.size()) {
            throw new BusinessException(500, "策略持仓保存失败");
        }
    }

    @Override
    public List<StrategyHoldingResponse> listHoldings(Long strategyId) {
        Strategy strategy = strategyMapper.selectById(strategyId);
        if (strategy == null) {
            throw new BusinessException(404, "策略不存在");
        }
        return strategyHoldingMapper.selectHoldingList(strategyId);
    }

    private void validateFundsExist(List<Long> fundIds) {
        List<Long> distinctFundIds = fundIds.stream()
                .collect(Collectors.collectingAndThen(Collectors.toCollection(LinkedHashSet::new), List::copyOf));
        List<Fund> funds = fundMapper.selectBatchIds(distinctFundIds);
        Set<Long> existingIds = funds.stream().map(Fund::getId).collect(Collectors.toSet());
        List<Long> missingIds = distinctFundIds.stream()
                .filter(fundId -> !existingIds.contains(fundId))
                .toList();
        if (!missingIds.isEmpty()) {
            throw new BusinessException(400, "部分基金不存在: " + missingIds);
        }
    }

    private String normalizeRole(String roleType) {
        if (roleType == null || roleType.isBlank()) {
            return "CORE";
        }
        return roleType.trim().toUpperCase();
    }
}
