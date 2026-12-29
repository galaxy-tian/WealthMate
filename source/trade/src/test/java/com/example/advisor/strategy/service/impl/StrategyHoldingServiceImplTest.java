package com.example.advisor.strategy.service.impl;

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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StrategyHoldingServiceImplTest {

    @Mock
    private StrategyHoldingMapper strategyHoldingMapper;
    @Mock
    private StrategyMapper strategyMapper;
    @Mock
    private FundMapper fundMapper;

    @InjectMocks
    private StrategyHoldingServiceImpl strategyHoldingService;

    @Test
    void saveHoldingsSuccess() {
        StrategyHoldingSaveRequest request = new StrategyHoldingSaveRequest();
        request.setStrategyId(1L);
        request.setHoldings(List.of(
                buildHolding(1L, "0.25"),
                buildHolding(2L, "0.25"),
                buildHolding(3L, "0.25"),
                buildHolding(4L, "0.25")));

        Strategy strategy = new Strategy();
        strategy.setId(1L);
        Fund fund1 = buildFund(1L);
        Fund fund2 = buildFund(2L);
        Fund fund3 = buildFund(3L);
        Fund fund4 = buildFund(4L);

        when(strategyMapper.selectById(1L)).thenReturn(strategy);
        when(fundMapper.selectBatchIds(any())).thenReturn(List.of(fund1, fund2, fund3, fund4));
        when(strategyHoldingMapper.batchInsert(any())).thenReturn(4);

        strategyHoldingService.saveHoldings(request);

        ArgumentCaptor<List<StrategyHolding>> captor = ArgumentCaptor.forClass(List.class);
        verify(strategyHoldingMapper).batchInsert(captor.capture());
        assertEquals(4, captor.getValue().size());
        assertEquals(0, new BigDecimal("0.25").compareTo(captor.getValue().get(0).getTargetWeight()));
    }

    @Test
    void saveHoldingsWithWeightSumNotOneThrowsBusinessException() {
        StrategyHoldingSaveRequest request = new StrategyHoldingSaveRequest();
        request.setStrategyId(1L);
        request.setHoldings(List.of(buildHolding(1L, "0.8")));

        Strategy strategy = new Strategy();
        strategy.setId(1L);
        when(strategyMapper.selectById(1L)).thenReturn(strategy);

        BusinessException exception = assertThrows(BusinessException.class, () -> strategyHoldingService.saveHoldings(request));

        assertEquals(400, exception.getCode());
    }

    @Test
    void listHoldingsSuccess() {
        Strategy strategy = new Strategy();
        strategy.setId(1L);
        StrategyHoldingResponse response = new StrategyHoldingResponse();
        response.setStrategyId(1L);
        response.setFundId(1L);

        when(strategyMapper.selectById(1L)).thenReturn(strategy);
        when(strategyHoldingMapper.selectHoldingList(1L)).thenReturn(List.of(response));

        List<StrategyHoldingResponse> result = strategyHoldingService.listHoldings(1L);

        assertEquals(1, result.size());
        assertEquals(1L, result.get(0).getFundId());
    }

    private StrategyHoldingItemRequest buildHolding(Long fundId, String weight) {
        StrategyHoldingItemRequest item = new StrategyHoldingItemRequest();
        item.setFundId(fundId);
        item.setTargetWeight(new BigDecimal(weight));
        item.setSortNo(1);
        return item;
    }

    private Fund buildFund(Long fundId) {
        Fund fund = new Fund();
        fund.setId(fundId);
        return fund;
    }
}
