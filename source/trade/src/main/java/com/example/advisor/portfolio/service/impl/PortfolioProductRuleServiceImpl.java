package com.example.advisor.portfolio.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.portfolio.dto.PortfolioProductRuleRequest;
import com.example.advisor.portfolio.dto.PortfolioProductRuleResponse;
import com.example.advisor.portfolio.dto.PortfolioProductRuleStatusRequest;
import com.example.advisor.portfolio.entity.PortfolioProductRule;
import com.example.advisor.portfolio.mapper.PortfolioProductMapper;
import com.example.advisor.portfolio.mapper.PortfolioProductRuleMapper;
import com.example.advisor.portfolio.service.PortfolioProductRuleService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class PortfolioProductRuleServiceImpl implements PortfolioProductRuleService {

    private final PortfolioProductMapper portfolioProductMapper;
    private final PortfolioProductRuleMapper portfolioProductRuleMapper;

    @Override
    public PortfolioProductRuleResponse getRule(Long productId) {
        assertProductExists(productId);
        PortfolioProductRule rule = findRule(productId);
        return rule == null ? null : toResponse(rule);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createRule(Long productId, PortfolioProductRuleRequest request) {
        portfolioProductMapper.checkHandoffEditable(productId);
        assertProductExists(productId);
        validateRuleRequest(request);
        if (findRule(productId) != null) {
            throw new BusinessException(400, "product rule already exists, please use PUT to update");
        }
        PortfolioProductRule rule = new PortfolioProductRule();
        fillRule(rule, productId, request);
        int insertCount = portfolioProductRuleMapper.insert(rule);
        if (insertCount != 1 || rule.getId() == null) {
            throw new BusinessException(500, "product rule create failed");
        }
        return rule.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateRule(Long productId, PortfolioProductRuleRequest request) {
        portfolioProductMapper.checkHandoffEditable(productId);
        assertProductExists(productId);
        validateRuleRequest(request);
        PortfolioProductRule rule = findRule(productId);
        if (rule == null) {
            rule = new PortfolioProductRule();
            fillRule(rule, productId, request);
            if (portfolioProductRuleMapper.insert(rule) != 1) {
                throw new BusinessException(500, "product rule create failed");
            }
            return;
        }
        fillRule(rule, productId, request);
        if (portfolioProductRuleMapper.updateById(rule) != 1) {
            throw new BusinessException(500, "product rule update failed");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateStatus(Long productId, PortfolioProductRuleStatusRequest request) {
        portfolioProductMapper.checkHandoffEditable(productId);
        assertProductExists(productId);
        PortfolioProductRule rule = findRule(productId);
        if (rule == null) {
            throw new BusinessException(404, "product rule does not exist");
        }
        rule.setStatus(normalizeStatus(request.getStatus()));
        if (portfolioProductRuleMapper.updateById(rule) != 1) {
            throw new BusinessException(500, "product rule status update failed");
        }
    }

    private void assertProductExists(Long productId) {
        if (portfolioProductMapper.selectById(productId) == null) {
            throw new BusinessException(404, "组合产品不存在");
        }
    }

    private PortfolioProductRule findRule(Long productId) {
        return portfolioProductRuleMapper.selectOne(new LambdaQueryWrapper<PortfolioProductRule>()
                .eq(PortfolioProductRule::getProductId, productId)
                .last("LIMIT 1"));
    }

    private void fillRule(PortfolioProductRule rule, Long productId, PortfolioProductRuleRequest request) {
        rule.setProductId(productId);
        rule.setMinBuyAmount(request.getMinBuyAmount());
        rule.setMinAppendAmount(request.getMinAppendAmount());
        rule.setMinRedeemAmount(request.getMinRedeemAmount());
        rule.setLockPeriodDays(request.getLockPeriodDays());
        rule.setFeeRule(trimToNull(request.getFeeRule()));
        rule.setRedeemRule(trimToNull(request.getRedeemRule()));
        rule.setStatus(StringUtils.hasText(request.getStatus()) ? normalizeStatus(request.getStatus()) : "ACTIVE");
    }

    private void validateRuleRequest(PortfolioProductRuleRequest request) {
        assertNonNegative(request.getMinBuyAmount(), "minBuyAmount");
        assertNonNegative(request.getMinAppendAmount(), "minAppendAmount");
        assertNonNegative(request.getMinRedeemAmount(), "minRedeemAmount");
        if (request.getLockPeriodDays() != null && request.getLockPeriodDays() < 0) {
            throw new BusinessException(400, "lockPeriodDays cannot be negative");
        }
    }

    private void assertNonNegative(BigDecimal value, String fieldName) {
        if (value != null && value.compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessException(400, fieldName + " cannot be negative");
        }
    }

    private String normalizeStatus(String status) {
        if (!StringUtils.hasText(status)) {
            throw new BusinessException(400, "status cannot be blank");
        }
        return status.trim().toUpperCase(Locale.ROOT);
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private PortfolioProductRuleResponse toResponse(PortfolioProductRule rule) {
        PortfolioProductRuleResponse response = new PortfolioProductRuleResponse();
        response.setRuleId(rule.getId());
        response.setProductId(rule.getProductId());
        response.setMinBuyAmount(rule.getMinBuyAmount());
        response.setMinAppendAmount(rule.getMinAppendAmount());
        response.setMinRedeemAmount(rule.getMinRedeemAmount());
        response.setLockPeriodDays(rule.getLockPeriodDays());
        response.setFeeRule(rule.getFeeRule());
        response.setRedeemRule(rule.getRedeemRule());
        response.setStatus(rule.getStatus());
        response.setCreatedAt(rule.getCreatedAt());
        response.setUpdatedAt(rule.getUpdatedAt());
        return response;
    }
}
