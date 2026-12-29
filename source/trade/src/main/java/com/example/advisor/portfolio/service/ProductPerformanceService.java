package com.example.advisor.portfolio.service;

import com.example.advisor.portfolio.dto.ProductPerformanceResponse;

import java.util.List;

public interface ProductPerformanceService {

    List<ProductPerformanceResponse> listPerformance(Long productId);
}
