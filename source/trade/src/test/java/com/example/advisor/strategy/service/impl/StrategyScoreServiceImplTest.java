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
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StrategyScoreServiceImplTest {

    @Mock
    private StrategyMapper strategyMapper;
    @Mock
    private StrategyHoldingService strategyHoldingService;
    @Mock
    private StrategyFactorScoreMapper strategyFactorScoreMapper;

    private StrategyScoreServiceImpl strategyScoreService;

    @BeforeEach
    void setUp() {
        strategyScoreService = new StrategyScoreServiceImpl(
                strategyMapper,
                strategyHoldingService,
                strategyFactorScoreMapper,
                new ObjectMapper()
        );
    }

    @Test
    void calculateScoresSuccess() {
        LocalDate scoreDate = LocalDate.of(2026, 5, 15);
        StrategyScoreRequest request = buildScoreRequest(scoreDate, List.of(1L, 2L));

        Strategy strategy = new Strategy();
        strategy.setId(1L);
        StrategyHoldingResponse holding = new StrategyHoldingResponse();
        holding.setFundId(101L);
        holding.setFundCode("510300");

        StrategyScoreFactorValueDTO value1 = buildFactorValue(1L, "RET_1Y", "近一年收益率", "1.000000");
        StrategyScoreFactorValueDTO value2 = buildFactorValue(2L, "SHARPE", "夏普比率", "3.000000");

        StrategyFactorScoreResponse scoreResponse = new StrategyFactorScoreResponse();
        scoreResponse.setStrategyId(1L);
        scoreResponse.setFundId(101L);
        scoreResponse.setScoreDate(scoreDate);
        scoreResponse.setTotalScore(new BigDecimal("2.000000"));

        when(strategyMapper.selectById(1L)).thenReturn(strategy);
        when(strategyHoldingService.listHoldings(1L)).thenReturn(List.of(holding));
        when(strategyFactorScoreMapper.selectLatestFactorValues(101L, List.of(1L, 2L))).thenReturn(List.of(value1, value2));
        when(strategyFactorScoreMapper.selectScoreList(1L)).thenReturn(List.of(scoreResponse));

        List<StrategyFactorScoreResponse> result = strategyScoreService.calculateScores(request);

        ArgumentCaptor<BigDecimal> scoreCaptor = ArgumentCaptor.forClass(BigDecimal.class);
        ArgumentCaptor<String> jsonCaptor = ArgumentCaptor.forClass(String.class);
        verify(strategyFactorScoreMapper).upsertScore(eq(1L), eq(101L), eq(scoreDate), scoreCaptor.capture(), jsonCaptor.capture());
        assertEquals(0, new BigDecimal("2.000000").compareTo(scoreCaptor.getValue()));
        assertTrue(jsonCaptor.getValue().contains("RET_1Y"));
        assertEquals(1, result.size());
    }

    @Test
    void calculateScoresWithEmptyFactorIdsThrowsBusinessException() {
        StrategyScoreRequest request = buildScoreRequest(LocalDate.now(), List.of());
        Strategy strategy = new Strategy();
        strategy.setId(1L);
        when(strategyMapper.selectById(1L)).thenReturn(strategy);

        BusinessException exception = assertThrows(BusinessException.class, () -> strategyScoreService.calculateScores(request));

        assertEquals(400, exception.getCode());
    }

    @Test
    void calculateScoresWithoutHoldingsThrowsBusinessException() {
        StrategyScoreRequest request = buildScoreRequest(LocalDate.now(), List.of(1L));
        Strategy strategy = new Strategy();
        strategy.setId(1L);

        when(strategyMapper.selectById(1L)).thenReturn(strategy);
        when(strategyHoldingService.listHoldings(1L)).thenReturn(List.of());

        BusinessException exception = assertThrows(BusinessException.class, () -> strategyScoreService.calculateScores(request));

        assertEquals(400, exception.getCode());
    }

    @Test
    void calculateScoresWithMissingFactorValuesStoresZeroScore() {
        LocalDate scoreDate = LocalDate.of(2026, 5, 15);
        StrategyScoreRequest request = buildScoreRequest(scoreDate, List.of(1L, 2L));

        Strategy strategy = new Strategy();
        strategy.setId(1L);
        StrategyHoldingResponse holding = new StrategyHoldingResponse();
        holding.setFundId(101L);

        StrategyFactorScoreResponse scoreResponse = new StrategyFactorScoreResponse();
        scoreResponse.setStrategyId(1L);
        scoreResponse.setFundId(101L);
        scoreResponse.setScoreDate(scoreDate);
        scoreResponse.setTotalScore(BigDecimal.ZERO.setScale(6));

        when(strategyMapper.selectById(1L)).thenReturn(strategy);
        when(strategyHoldingService.listHoldings(1L)).thenReturn(List.of(holding));
        when(strategyFactorScoreMapper.selectLatestFactorValues(101L, List.of(1L, 2L))).thenReturn(List.of());
        when(strategyFactorScoreMapper.selectScoreList(1L)).thenReturn(List.of(scoreResponse));

        strategyScoreService.calculateScores(request);

        ArgumentCaptor<BigDecimal> scoreCaptor = ArgumentCaptor.forClass(BigDecimal.class);
        ArgumentCaptor<String> jsonCaptor = ArgumentCaptor.forClass(String.class);
        verify(strategyFactorScoreMapper).upsertScore(eq(1L), eq(101L), eq(scoreDate), scoreCaptor.capture(), jsonCaptor.capture());
        assertEquals(0, BigDecimal.ZERO.setScale(6).compareTo(scoreCaptor.getValue()));
        assertEquals("[]", jsonCaptor.getValue());
    }

    private StrategyScoreRequest buildScoreRequest(LocalDate scoreDate, List<Long> factorIds) {
        StrategyScoreRequest request = new StrategyScoreRequest();
        request.setStrategyId(1L);
        request.setScoreDate(scoreDate);
        request.setFactorIds(factorIds);
        return request;
    }

    private StrategyScoreFactorValueDTO buildFactorValue(Long factorId, String factorCode, String factorName, String value) {
        StrategyScoreFactorValueDTO dto = new StrategyScoreFactorValueDTO();
        dto.setFactorId(factorId);
        dto.setFactorCode(factorCode);
        dto.setFactorName(factorName);
        dto.setFactorValue(new BigDecimal(value));
        return dto;
    }
}
