package com.example.advisor.portfolio.service;

import com.example.advisor.portfolio.dto.ProductRiskCheckResponse;

public interface ProductRiskService {

    ProductRiskCheckResponse checkProductRisk(Long productId);
}
