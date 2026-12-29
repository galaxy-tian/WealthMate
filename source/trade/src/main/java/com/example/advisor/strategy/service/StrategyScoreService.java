package com.example.advisor.strategy.service;

import com.example.advisor.strategy.dto.StrategyFactorScoreResponse;
import com.example.advisor.strategy.dto.StrategyScoreRequest;

import java.util.List;

public interface StrategyScoreService {

    List<StrategyFactorScoreResponse> calculateScores(StrategyScoreRequest request);

    List<StrategyFactorScoreResponse> listScores(Long strategyId);
}
