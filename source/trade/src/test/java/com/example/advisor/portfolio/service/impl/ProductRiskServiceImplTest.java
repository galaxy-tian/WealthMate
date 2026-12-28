package com.example.advisor.portfolio.service.impl;

import com.example.advisor.portfolio.dto.PortfolioHoldingResponse;
import com.example.advisor.portfolio.dto.ProductRiskCheckResponse;
import com.example.advisor.portfolio.entity.PortfolioProduct;
import com.example.advisor.portfolio.entity.PortfolioProductAssetAllocation;
import com.example.advisor.portfolio.entity.PortfolioProductRule;
import com.example.advisor.portfolio.mapper.PortfolioProductAssetAllocationMapper;
import com.example.advisor.portfolio.entity.ProductRiskRule;
import com.example.advisor.portfolio.mapper.PortfolioProductMapper;
import com.example.advisor.portfolio.mapper.PortfolioProductRuleMapper;
import com.example.advisor.portfolio.mapper.ProductRiskRuleMapper;
import com.example.advisor.portfolio.service.PortfolioHoldingService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductRiskServiceImplTest {

    @Mock
    private PortfolioProductMapper portfolioProductMapper;
    @Mock
    private ProductRiskRuleMapper productRiskRuleMapper;
    @Mock
    private PortfolioHoldingService portfolioHoldingService;
    @Mock
    private PortfolioProductAssetAllocationMapper portfolioProductAssetAllocationMapper;
    @Mock
    private PortfolioProductRuleMapper portfolioProductRuleMapper;

    @InjectMocks
    private ProductRiskServiceImpl productRiskService;

    @Test
    void checkProductRiskReturnsWarningOnlyForSingleFundOverLimit() {
        PortfolioProduct product = new PortfolioProduct();
        product.setId(1L);
        product.setRiskLevel("MEDIUM");

        PortfolioHoldingResponse holding = new PortfolioHoldingResponse();
        holding.setFundId(1L);
        holding.setTargetWeight(BigDecimal.ONE);
        holding.setRiskLevel(2);

        when(portfolioProductMapper.selectById(1L)).thenReturn(product);
        when(portfolioHoldingService.listHoldings(1L)).thenReturn(List.of(holding));
        when(portfolioProductAssetAllocationMapper.selectList(org.mockito.ArgumentMatchers.any()))
                .thenReturn(validAllocations());
        when(portfolioProductRuleMapper.selectOne(org.mockito.ArgumentMatchers.any())).thenReturn(validRule());
        when(productRiskRuleMapper.selectList(org.mockito.ArgumentMatchers.any())).thenReturn(List.of());

        ProductRiskCheckResponse response = productRiskService.checkProductRisk(1L);

        assertTrue(response.isPassed());
        assertTrue(response.getMessages().stream().anyMatch(message -> message.contains("fundId=1")));
    }

    @Test
    void checkProductRiskWithWeightSumNotOneReturnsFailed() {
        PortfolioProduct product = new PortfolioProduct();
        product.setId(2L);
        product.setRiskLevel("MEDIUM");

        PortfolioHoldingResponse holding = new PortfolioHoldingResponse();
        holding.setFundId(1L);
        holding.setTargetWeight(new BigDecimal("0.8"));
        holding.setRiskLevel(2);

        ProductRiskRule totalWeightRule = new ProductRiskRule();
        totalWeightRule.setRuleCode("TOTAL_WEIGHT_SUM");
        totalWeightRule.setRuleValue("1.0");

        when(portfolioProductMapper.selectById(2L)).thenReturn(product);
        when(portfolioHoldingService.listHoldings(2L)).thenReturn(List.of(holding));
        when(portfolioProductAssetAllocationMapper.selectList(org.mockito.ArgumentMatchers.any()))
                .thenReturn(validAllocations());
        when(portfolioProductRuleMapper.selectOne(org.mockito.ArgumentMatchers.any())).thenReturn(validRule());
        when(productRiskRuleMapper.selectList(org.mockito.ArgumentMatchers.any())).thenReturn(List.of(totalWeightRule));

        ProductRiskCheckResponse response = productRiskService.checkProductRisk(2L);

        assertFalse(response.isPassed());
        assertEquals(1, response.getMessages().size());
    }

    @Test
    void checkProductRiskWithoutHoldingsReturnsFailed() {
        PortfolioProduct product = new PortfolioProduct();
        product.setId(3L);
        product.setRiskLevel("MEDIUM");

        when(portfolioProductMapper.selectById(3L)).thenReturn(product);
        when(portfolioHoldingService.listHoldings(3L)).thenReturn(List.of());

        ProductRiskCheckResponse response = productRiskService.checkProductRisk(3L);

        assertFalse(response.isPassed());
        assertTrue(response.getMessages().get(0).length() > 0);
    }

    private List<PortfolioProductAssetAllocation> validAllocations() {
        PortfolioProductAssetAllocation stock = new PortfolioProductAssetAllocation();
        stock.setAssetType("EQUITY");
        stock.setTargetRatio(new BigDecimal("0.6"));
        PortfolioProductAssetAllocation bond = new PortfolioProductAssetAllocation();
        bond.setAssetType("BOND");
        bond.setTargetRatio(new BigDecimal("0.4"));
        return List.of(stock, bond);
    }

    private PortfolioProductRule validRule() {
        PortfolioProductRule rule = new PortfolioProductRule();
        rule.setMinBuyAmount(new BigDecimal("100.00"));
        rule.setMinRedeemAmount(new BigDecimal("100.00"));
        return rule;
    }
}
