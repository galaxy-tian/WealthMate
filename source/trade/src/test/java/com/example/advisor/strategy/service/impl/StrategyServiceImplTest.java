package com.example.advisor.strategy.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.strategy.dto.StrategyBacktestResponse;
import com.example.advisor.strategy.dto.StrategyCreateRequest;
import com.example.advisor.strategy.dto.StrategyDetailResponse;
import com.example.advisor.strategy.dto.StrategyHoldingResponse;
import com.example.advisor.strategy.dto.StrategyQueryRequest;
import com.example.advisor.strategy.dto.StrategyResponse;
import com.example.advisor.strategy.entity.Strategy;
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
import com.example.advisor.fund.mapper.FundMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StrategyServiceImplTest {

    @Mock
    private StrategyMapper strategyMapper;
    @Mock
    private StrategyHoldingService strategyHoldingService;
    @Mock
    private StrategyHoldingMapper strategyHoldingMapper;
    @Mock
    private StrategyAssetAllocationMapper strategyAssetAllocationMapper;
    @Mock
    private StrategyPerformanceMapper strategyPerformanceMapper;
    @Mock
    private StrategyRiskMetricMapper strategyRiskMetricMapper;
    @Mock
    private StrategyBacktestService strategyBacktestService;
    @Mock
    private StrategyBacktestMapper strategyBacktestMapper;
    @Mock
    private StrategyRebalanceRecordMapper strategyRebalanceRecordMapper;
    @Mock
    private StrategyWarningMapper strategyWarningMapper;
    @Mock
    private FundMapper fundMapper;

    @InjectMocks
    private StrategyServiceImpl strategyService;

    @Test
    void createStrategySuccess() {
        StrategyCreateRequest request = new StrategyCreateRequest();
        request.setStrategyCode(" STRATEGY_001 ");
        request.setStrategyName(" 演示策略 ");
        request.setStrategyType("asset_allocation");
        request.setRiskLevel("medium");
        request.setDescription(" 课程验收 ");

        when(strategyMapper.selectCount(any())).thenReturn(0L);
        when(strategyMapper.insert(any(Strategy.class))).thenAnswer(invocation -> {
            Strategy strategy = invocation.getArgument(0);
            strategy.setId(100L);
            return 1;
        });

        Long strategyId = strategyService.createStrategy(request);

        assertEquals(100L, strategyId);
        ArgumentCaptor<Strategy> captor = ArgumentCaptor.forClass(Strategy.class);
        verify(strategyMapper).insert(captor.capture());
        Strategy saved = captor.getValue();
        assertEquals("STRATEGY_001", saved.getStrategyCode());
        assertEquals("演示策略", saved.getStrategyName());
        assertEquals("ASSET_ALLOCATION", saved.getStrategyType());
        assertEquals("MEDIUM", saved.getRiskLevel());
        assertEquals("DRAFT", saved.getStatus());
    }

    @Test
    void createStrategyDuplicateCodeThrowsBusinessException() {
        StrategyCreateRequest request = new StrategyCreateRequest();
        request.setStrategyCode("STRATEGY_DUP");
        request.setStrategyName("重复策略");
        request.setStrategyType("ASSET_ALLOCATION");
        request.setRiskLevel("MEDIUM");

        when(strategyMapper.selectCount(any())).thenReturn(1L);

        BusinessException exception = assertThrows(BusinessException.class, () -> strategyService.createStrategy(request));

        assertEquals(400, exception.getCode());
    }

    @Test
    void createStrategyWithUniqueKeyConflictThrowsBusinessException() {
        StrategyCreateRequest request = new StrategyCreateRequest();
        request.setStrategyCode("STRATEGY_DUP");
        request.setStrategyName("重复策略");
        request.setStrategyType("ASSET_ALLOCATION");
        request.setRiskLevel("MEDIUM");

        when(strategyMapper.selectCount(any())).thenReturn(0L);
        when(strategyMapper.insert(any(Strategy.class))).thenThrow(new DataIntegrityViolationException("duplicate"));

        BusinessException exception = assertThrows(BusinessException.class, () -> strategyService.createStrategy(request));

        assertEquals(400, exception.getCode());
        assertFalse(exception.getMessage().isBlank());
    }

    @Test
    void searchStrategiesSuccess() {
        StrategyQueryRequest request = new StrategyQueryRequest();
        request.setPageNo(1);
        request.setPageSize(10);

        StrategyResponse response = new StrategyResponse();
        response.setStrategyId(1L);
        response.setStrategyCode("CSI300_ENHANCED_STRATEGY");

        Page<StrategyResponse> page = new Page<>(1, 10);
        page.setTotal(1);
        page.setRecords(List.of(response));

        when(strategyMapper.selectStrategyPage(any(Page.class), any(StrategyQueryRequest.class))).thenReturn(page);

        PageResult<StrategyResponse> result = strategyService.searchStrategies(request);

        assertEquals(1, result.getTotal());
        assertEquals(1, result.getRecords().size());
        assertTrue(result.getRecords().get(0).getStrategyCode().contains("CSI300"));
    }

    @Test
    void getStrategyDetailSuccess() {
        StrategyResponse response = new StrategyResponse();
        response.setStrategyId(1L);
        response.setStrategyCode("CSI300_ENHANCED_STRATEGY");
        response.setStrategyName("沪深300增强选基策略");
        response.setStatus("ACTIVE");

        StrategyHoldingResponse holding = new StrategyHoldingResponse();
        holding.setFundId(1L);
        StrategyBacktestResponse backtest = new StrategyBacktestResponse();
        backtest.setStrategyId(1L);
        Strategy strategy = new Strategy();
        strategy.setId(1L);

        when(strategyMapper.selectStrategyDetail(1L)).thenReturn(response);
        when(strategyMapper.selectById(1L)).thenReturn(strategy);
        when(strategyAssetAllocationMapper.selectList(any())).thenReturn(List.of());
        when(strategyPerformanceMapper.selectList(any())).thenReturn(List.of());
        when(strategyHoldingService.listHoldings(1L)).thenReturn(List.of(holding));
        when(strategyBacktestService.listBacktests(1L)).thenReturn(List.of(backtest));

        StrategyDetailResponse detail = strategyService.getStrategyDetail(1L);

        assertEquals("CSI300_ENHANCED_STRATEGY", detail.getStrategyCode());
        assertEquals(1, detail.getHoldings().size());
        assertEquals(1, detail.getBacktests().size());
    }

    @Test
    void getStrategyDetailForMissingStrategyThrowsBusinessException() {
        when(strategyMapper.selectStrategyDetail(anyLong())).thenReturn(null);

        BusinessException exception = assertThrows(BusinessException.class, () -> strategyService.getStrategyDetail(999L));

        assertEquals(404, exception.getCode());
    }
}
