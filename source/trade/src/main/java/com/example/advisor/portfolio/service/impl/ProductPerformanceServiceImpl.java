package com.example.advisor.portfolio.service.impl;

import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.portfolio.dto.ProductPerformanceResponse;
import com.example.advisor.portfolio.entity.PortfolioProduct;
import com.example.advisor.portfolio.mapper.PortfolioProductMapper;
import com.example.advisor.portfolio.mapper.ProductPerformanceMapper;
import com.example.advisor.portfolio.service.ProductPerformanceService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ProductPerformanceServiceImpl implements ProductPerformanceService {

    private final PortfolioProductMapper portfolioProductMapper;
    private final ProductPerformanceMapper productPerformanceMapper;

    @Override
    public List<ProductPerformanceResponse> listPerformance(Long productId) {
        PortfolioProduct product = portfolioProductMapper.selectById(productId);
        if (product == null) {
            throw new BusinessException(404, "组合产品不存在");
        }
        return productPerformanceMapper.selectPerformanceList(productId);
    }
}
