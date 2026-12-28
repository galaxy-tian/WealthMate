package com.example.advisor.strategy.controller;

import com.example.advisor.common.api.PageResult;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.common.exception.GlobalExceptionHandler;
import com.example.advisor.strategy.dto.StrategyDetailResponse;
import com.example.advisor.strategy.dto.StrategyResponse;
import com.example.advisor.strategy.service.StrategyBacktestService;
import com.example.advisor.strategy.service.StrategyService;
import com.example.advisor.strategy.service.StrategyWarningService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class StrategyControllerTest {

    @Mock
    private StrategyService strategyService;
    @Mock
    private StrategyBacktestService strategyBacktestService;
    @Mock
    private StrategyWarningService strategyWarningService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new StrategyController(strategyService, strategyBacktestService, strategyWarningService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void getStrategiesReturnsSuccessResponse() throws Exception {
        StrategyResponse response = new StrategyResponse();
        response.setStrategyId(1L);
        response.setStrategyCode("CSI300_ENHANCED_STRATEGY");
        PageResult<StrategyResponse> pageResult = PageResult.<StrategyResponse>builder()
                .records(List.of(response))
                .total(1)
                .pageNo(1)
                .pageSize(10)
                .build();

        when(strategyService.searchStrategies(any())).thenReturn(pageResult);

        mockMvc.perform(get("/api/strategies").param("pageNo", "1").param("pageSize", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.total").value(1));
    }

    @Test
    void createStrategyReturnsSuccessResponse() throws Exception {
        when(strategyService.createStrategy(any())).thenReturn(99L);

        mockMvc.perform(post("/api/strategies")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(new ObjectMapper().writeValueAsString(Map.of(
                                "strategyCode", "STRATEGY_WEB_001",
                                "strategyName", "演示策略",
                                "strategyType", "FUND_INDEX",
                                "riskLevel", "MEDIUM",
                                "description", "课程演示"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.strategyId").value(99));
    }

    @Test
    void getStrategyDetailWithBusinessExceptionReturnsUnifiedStructure() throws Exception {
        when(strategyService.getStrategyDetail(999L)).thenThrow(new BusinessException(404, "策略不存在"));

        mockMvc.perform(get("/api/strategies/999"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value(404));
    }
}
