package com.example.advisor.portfolio.service;

import com.example.advisor.portfolio.dto.PortfolioHoldingResponse;
import com.example.advisor.portfolio.dto.PortfolioHoldingSaveRequest;

import java.util.List;

public interface PortfolioHoldingService {

    void saveHoldings(PortfolioHoldingSaveRequest request);

    List<PortfolioHoldingResponse> listHoldings(Long productId);
}
