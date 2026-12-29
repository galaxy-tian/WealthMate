package com.example.advisor.portfolio.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.portfolio.dto.PortfolioHoldingResponse;
import com.example.advisor.portfolio.dto.ProductRiskCheckResponse;
import com.example.advisor.portfolio.entity.PortfolioProduct;
import com.example.advisor.portfolio.entity.PortfolioProductAssetAllocation;
import com.example.advisor.portfolio.entity.PortfolioProductRule;
import com.example.advisor.portfolio.entity.ProductRiskRule;
import com.example.advisor.portfolio.mapper.PortfolioProductAssetAllocationMapper;
import com.example.advisor.portfolio.mapper.PortfolioProductMapper;
import com.example.advisor.portfolio.mapper.PortfolioProductRuleMapper;
import com.example.advisor.portfolio.mapper.ProductRiskRuleMapper;
import com.example.advisor.portfolio.service.PortfolioHoldingService;
import com.example.advisor.portfolio.service.ProductRiskService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ProductRiskServiceImpl implements ProductRiskService {

    private static final BigDecimal DEFAULT_SINGLE_FUND_MAX_WEIGHT = new BigDecimal("0.2");
    private static final BigDecimal DEFAULT_TOTAL_WEIGHT = BigDecimal.ONE;

    private final PortfolioProductMapper portfolioProductMapper;
    private final HandoffProductIntegrity handoff;
    private final ProductRiskRuleMapper productRiskRuleMapper;
    private final PortfolioHoldingService portfolioHoldingService;
    private final PortfolioProductAssetAllocationMapper portfolioProductAssetAllocationMapper;
    private final PortfolioProductRuleMapper portfolioProductRuleMapper;

    @Override
    public ProductRiskCheckResponse checkProductRisk(Long productId) {
        PortfolioProduct product = portfolioProductMapper.selectById(productId);
        if (product == null) {
            throw new BusinessException(404, "组合产品不存在");
        }

        List<PortfolioHoldingResponse> holdings = portfolioHoldingService.listHoldings(productId);
        ProductRiskCheckResponse response = new ProductRiskCheckResponse();
        response.setProductId(productId);
        response.setPassed(true);
        try {
            handoff.verify(productId);
        } catch (BusinessException ex) {
            response.setPassed(false);
            response.getMessages().add(ex.getMessage());
            return response;
        }
        if (CollectionUtils.isEmpty(holdings)) {
            response.setPassed(false);
            response.getMessages().add("产品必须先配置成份基金");
            return response;
        }

        List<PortfolioProductAssetAllocation> allocations = portfolioProductAssetAllocationMapper.selectList(
                new LambdaQueryWrapper<PortfolioProductAssetAllocation>()
                        .eq(PortfolioProductAssetAllocation::getProductId, productId));
        if (CollectionUtils.isEmpty(allocations) || allocations.size() < 2) {
            response.setPassed(false);
            response.getMessages().add("产品至少需要两类资产配置");
            return response;
        }
        BigDecimal allocationTotal = allocations.stream()
                .map(PortfolioProductAssetAllocation::getTargetRatio)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (allocationTotal.compareTo(BigDecimal.ONE) != 0) {
            response.setPassed(false);
            response.getMessages().add("产品资产配置比例合计必须等于1");
            return response;
        }

        PortfolioProductRule productRule = portfolioProductRuleMapper.selectOne(new LambdaQueryWrapper<PortfolioProductRule>()
                .eq(PortfolioProductRule::getProductId, productId)
                .last("LIMIT 1"));
        if (productRule == null || productRule.getMinBuyAmount() == null || productRule.getMinRedeemAmount() == null) {
            response.setPassed(false);
            response.getMessages().add("产品交易和费用规则未配置完整");
            return response;
        }

        Map<String, ProductRiskRule> ruleMap = loadRuleMap(productId);
        BigDecimal totalWeightLimit = parseDecimalRule(ruleMap.get("TOTAL_WEIGHT_SUM"), DEFAULT_TOTAL_WEIGHT);
        BigDecimal singleFundWeightLimit = parseDecimalRule(ruleMap.get("SINGLE_FUND_MAX_WEIGHT"), DEFAULT_SINGLE_FUND_MAX_WEIGHT);

        BigDecimal totalWeight = holdings.stream()
                .map(PortfolioHoldingResponse::getTargetWeight)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (totalWeight.compareTo(totalWeightLimit) != 0) {
            response.setPassed(false);
            response.getMessages().add("产品成份权重之和必须等于1");
            return response;
        }

        for (PortfolioHoldingResponse holding : holdings) {
            if (holding.getTargetWeight().compareTo(singleFundWeightLimit) > 0) {
                response.getMessages().add("警告：单只基金权重超过20%，fundId=" + holding.getFundId());
            }
        }

        Integer productRiskLevel = mapRiskLevel(product.getRiskLevel());
        if (productRiskLevel != null) {
            for (PortfolioHoldingResponse holding : holdings) {
                if (holding.getRiskLevel() != null && holding.getRiskLevel() > productRiskLevel) {
                    response.setPassed(false);
                    response.getMessages().add("存在基金风险等级高于组合产品风险等级: fundId=" + holding.getFundId());
                    return response;
                }
            }
        }

        if (response.getMessages().isEmpty()) {
            response.getMessages().add("风控校验通过");
        }
        return response;
    }

    private Map<String, ProductRiskRule> loadRuleMap(Long productId) {
        List<ProductRiskRule> rules = productRiskRuleMapper.selectList(new LambdaQueryWrapper<ProductRiskRule>()
                .eq(ProductRiskRule::getProductId, productId)
                .eq(ProductRiskRule::getEnabled, 1));
        Map<String, ProductRiskRule> ruleMap = new HashMap<>();
        for (ProductRiskRule rule : rules) {
            ruleMap.put(rule.getRuleCode(), rule);
        }
        return ruleMap;
    }

    private BigDecimal parseDecimalRule(ProductRiskRule rule, BigDecimal defaultValue) {
        if (rule == null || rule.getRuleValue() == null || rule.getRuleValue().isBlank()) {
            return defaultValue;
        }
        return new BigDecimal(rule.getRuleValue().trim());
    }

    private Integer mapRiskLevel(String riskLevel) {
        if (riskLevel == null) {
            return null;
        }
        return switch (riskLevel.trim().toUpperCase()) {
            case "LOW", "R1", "C1" -> 1;
            case "MEDIUM_LOW", "R2", "C2" -> 2;
            case "MEDIUM", "R3", "C3" -> 3;
            case "MEDIUM_HIGH", "R4", "C4" -> 4;
            case "HIGH", "R5", "C5" -> 5;
            default -> null;
        };
    }
}
