package com.example.advisor.portfolio.service;

import com.example.advisor.portfolio.dto.PortfolioProductRuleRequest;
import com.example.advisor.portfolio.dto.PortfolioProductRuleResponse;
import com.example.advisor.portfolio.dto.PortfolioProductRuleStatusRequest;

public interface PortfolioProductRuleService {

    PortfolioProductRuleResponse getRule(Long productId);

    Long createRule(Long productId, PortfolioProductRuleRequest request);

    void updateRule(Long productId, PortfolioProductRuleRequest request);

    void updateStatus(Long productId, PortfolioProductRuleStatusRequest request);
}
