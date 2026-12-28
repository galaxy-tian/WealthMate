package com.example.advisor.strategy.service.impl;

import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.strategy.dto.StrategyFactorScoreResponse;
import com.example.advisor.strategy.dto.StrategyHoldingResponse;
import com.example.advisor.strategy.dto.StrategyScoreFactorValueDTO;
import com.example.advisor.strategy.dto.StrategyScoreRequest;
import com.example.advisor.strategy.entity.Strategy;
import com.example.advisor.strategy.mapper.StrategyFactorScoreMapper;
import com.example.advisor.strategy.mapper.StrategyMapper;
import com.example.advisor.strategy.service.StrategyHoldingService;
import com.example.advisor.strategy.service.StrategyScoreService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class StrategyScoreServiceImpl implements StrategyScoreService {

    private final StrategyMapper strategyMapper;
    private final StrategyHoldingService strategyHoldingService;
    private final StrategyFactorScoreMapper strategyFactorScoreMapper;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public List<StrategyFactorScoreResponse> calculateScores(StrategyScoreRequest request) {
        Strategy strategy = strategyMapper.selectById(request.getStrategyId());
        if (strategy == null) {
            throw new BusinessException(404, "策略不存在");
        }
        if (CollectionUtils.isEmpty(request.getFactorIds())) {
            throw new BusinessException(400, "factorIds cannot be empty");
        }

        List<Long> factorIds = request.getFactorIds().stream().distinct().toList();
        List<StrategyHoldingResponse> holdings = strategyHoldingService.listHoldings(request.getStrategyId());
        if (CollectionUtils.isEmpty(holdings)) {
            throw new BusinessException(400, "策略没有持仓基金");
        }

        for (StrategyHoldingResponse holding : holdings) {
            List<StrategyScoreFactorValueDTO> factorValues = strategyFactorScoreMapper.selectLatestFactorValues(holding.getFundId(), factorIds);
            BigDecimal totalScore = calculateAverageScore(factorValues);
            String detailJson = buildDetailJson(factorValues);
            strategyFactorScoreMapper.upsertScore(
                    request.getStrategyId(),
                    holding.getFundId(),
                    request.getScoreDate(),
                    totalScore,
                    detailJson
            );
        }

        return strategyFactorScoreMapper.selectScoreList(request.getStrategyId()).stream()
                .filter(score -> request.getScoreDate().equals(score.getScoreDate()))
                .collect(Collectors.toList());
    }

    @Override
    public List<StrategyFactorScoreResponse> listScores(Long strategyId) {
        Strategy strategy = strategyMapper.selectById(strategyId);
        if (strategy == null) {
            throw new BusinessException(404, "策略不存在");
        }
        return strategyFactorScoreMapper.selectScoreList(strategyId);
    }

    private BigDecimal calculateAverageScore(List<StrategyScoreFactorValueDTO> factorValues) {
        if (CollectionUtils.isEmpty(factorValues)) {
            return BigDecimal.ZERO.setScale(6, RoundingMode.HALF_UP);
        }
        BigDecimal sum = factorValues.stream()
                .map(StrategyScoreFactorValueDTO::getFactorValue)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return sum.divide(BigDecimal.valueOf(factorValues.size()), 6, RoundingMode.HALF_UP);
    }

    private String buildDetailJson(List<StrategyScoreFactorValueDTO> factorValues) {
        List<Map<String, Object>> details = new ArrayList<>();
        for (StrategyScoreFactorValueDTO factorValue : factorValues) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("factorId", factorValue.getFactorId());
            item.put("factorCode", factorValue.getFactorCode());
            item.put("factorName", factorValue.getFactorName());
            item.put("factorValue", factorValue.getFactorValue());
            details.add(item);
        }
        try {
            return objectMapper.writeValueAsString(details);
        } catch (JsonProcessingException ex) {
            throw new BusinessException(500, "策略因子评分明细生成失败");
        }
    }
}
