package com.example.advisor.strategy.service;

import com.example.advisor.strategy.dto.StrategyHoldingResponse;
import com.example.advisor.strategy.dto.StrategyHoldingSaveRequest;

import java.util.List;

public interface StrategyHoldingService {

    void saveHoldings(StrategyHoldingSaveRequest request);

    List<StrategyHoldingResponse> listHoldings(Long strategyId);
}
