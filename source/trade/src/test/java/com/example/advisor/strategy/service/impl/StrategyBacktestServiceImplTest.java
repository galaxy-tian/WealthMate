package com.example.advisor.strategy.service.impl;

import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.strategy.dto.StrategyBacktestCreateRequest;
import com.example.advisor.strategy.dto.StrategyBacktestResponse;
import com.example.advisor.strategy.entity.Strategy;
import com.example.advisor.strategy.entity.StrategyBacktest;
import com.example.advisor.strategy.mapper.StrategyBacktestMapper;
import com.example.advisor.strategy.mapper.StrategyMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StrategyBacktestServiceImplTest {

    @Mock
    private StrategyBacktestMapper strategyBacktestMapper;
    @Mock
    private StrategyMapper strategyMapper;

    @InjectMocks
    private StrategyBacktestServiceImpl strategyBacktestService;

    @Test
    void createBacktestSuccess() {
        StrategyBacktestCreateRequest request = new StrategyBacktestCreateRequest();
        request.setStrategyId(1L);
        request.setStartDate(LocalDate.of(2025, 1, 1));
        request.setEndDate(LocalDate.of(2025, 12, 31));
        request.setAnnualReturn(new BigDecimal("0.15"));

        Strategy strategy = new Strategy();
        strategy.setId(1L);
        strategy.setStrategyType("ASSET_ALLOCATION");
        strategy.setStrategyName("资产配置策略");

        when(strategyMapper.selectById(1L)).thenReturn(strategy);
        when(strategyBacktestMapper.insert(any(StrategyBacktest.class))).thenAnswer(invocation -> {
            StrategyBacktest backtest = invocation.getArgument(0);
            backtest.setId(88L);
            return 1;
        });
        StrategyBacktestResponse detail = new StrategyBacktestResponse();
        detail.setBacktestId(88L);
        when(strategyBacktestMapper.selectBacktestDetail(88L)).thenReturn(detail);

        Long backtestId = strategyBacktestService.createBacktest(request);

        assertEquals(88L, backtestId);
        ArgumentCaptor<StrategyBacktest> captor = ArgumentCaptor.forClass(StrategyBacktest.class);
        verify(strategyBacktestMapper).insert(captor.capture());
        assertEquals(LocalDate.of(2025, 12, 31), captor.getValue().getEndDate());
    }

    @Test
    void createBacktestWithEndDateEarlierThanStartDateThrowsBusinessException() {
        StrategyBacktestCreateRequest request = new StrategyBacktestCreateRequest();
        request.setStrategyId(1L);
        request.setStartDate(LocalDate.of(2025, 12, 31));
        request.setEndDate(LocalDate.of(2025, 1, 1));

        Strategy strategy = new Strategy();
        strategy.setId(1L);
        strategy.setStrategyType("ASSET_ALLOCATION");
        when(strategyMapper.selectById(1L)).thenReturn(strategy);

        BusinessException exception = assertThrows(BusinessException.class, () -> strategyBacktestService.createBacktest(request));

        assertEquals(400, exception.getCode());
    }

    @Test
    void listBacktestsSuccess() {
        Strategy strategy = new Strategy();
        strategy.setId(1L);
        strategy.setStrategyType("ASSET_ALLOCATION");

        StrategyBacktestResponse response = new StrategyBacktestResponse();
        response.setStrategyId(1L);
        response.setDescription("回测");

        when(strategyMapper.selectById(1L)).thenReturn(strategy);
        when(strategyBacktestMapper.selectBacktestList(1L)).thenReturn(List.of(response));

        List<StrategyBacktestResponse> result = strategyBacktestService.listBacktests(1L);

        assertEquals(1, result.size());
        assertEquals("回测", result.get(0).getDescription());
    }
}
