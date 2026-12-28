package com.example.advisor.suitability.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.customer.entity.Customer;
import com.example.advisor.customer.mapper.CustomerMapper;
import com.example.advisor.portfolio.entity.PortfolioProduct;
import com.example.advisor.portfolio.mapper.PortfolioProductMapper;
import com.example.advisor.suitability.dto.SuitabilityCheckRequest;
import com.example.advisor.suitability.entity.SuitabilityCheck;
import com.example.advisor.suitability.mapper.SuitabilityCheckMapper;
import com.example.advisor.suitability.service.SuitabilityCheckService;
import com.example.advisor.suitability.support.RiskLevelComparator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class SuitabilityCheckServiceImpl implements SuitabilityCheckService {

    private final CustomerMapper customerMapper;
    private final PortfolioProductMapper portfolioProductMapper;
    private final SuitabilityCheckMapper suitabilityCheckMapper;
    private final RiskLevelComparator riskLevelComparator;

    @Override
    public SuitabilityCheck check(SuitabilityCheckRequest request) {
        if (request.getCustomerId() == null) {
            throw new BusinessException(400, "客户ID不能为空");
        }
        if (request.getProductId() == null) {
            throw new BusinessException(400, "组合产品ID不能为空");
        }
        Customer customer = customerMapper.selectById(request.getCustomerId());
        if (customer == null) {
            throw new BusinessException(404, "客户不存在");
        }
        PortfolioProduct product = portfolioProductMapper.selectById(request.getProductId());
        if (product == null) {
            throw new BusinessException(404, "组合产品不存在");
        }

        boolean confirmed = Boolean.TRUE.equals(request.getCustomerConfirmed());
        boolean matched = riskLevelComparator.matches(customer.getRiskLevel(), product.getRiskLevel());
        SuitabilityCheck check = new SuitabilityCheck();
        check.setCustomerId(customer.getId());
        check.setProductId(product.getId());
        check.setCustomerRiskLevel(customer.getRiskLevel());
        check.setProductRiskLevel(product.getRiskLevel());
        check.setCheckedAt(LocalDateTime.now());
        if (matched) {
            check.setCheckResult("PASS");
            check.setConfirmRequired(0);
            check.setCustomerConfirmed(0);
        } else {
            check.setCheckResult("CONFIRM_REQUIRED");
            check.setMismatchReason("客户风险等级低于组合产品风险等级");
            check.setConfirmRequired(1);
            check.setCustomerConfirmed(confirmed ? 1 : 0);
        }
        suitabilityCheckMapper.insert(check);
        return check;
    }

    @Override
    public PageResult<SuitabilityCheck> searchChecks(Long customerId, Long productId, String checkResult, Integer pageNo, Integer pageSize) {
        LambdaQueryWrapper<SuitabilityCheck> wrapper = new LambdaQueryWrapper<>();
        if (customerId != null) {
            wrapper.eq(SuitabilityCheck::getCustomerId, customerId);
        }
        if (productId != null) {
            wrapper.eq(SuitabilityCheck::getProductId, productId);
        }
        if (StringUtils.hasText(checkResult)) {
            wrapper.eq(SuitabilityCheck::getCheckResult, checkResult);
        }
        wrapper.orderByDesc(SuitabilityCheck::getId);
        Page<SuitabilityCheck> page = suitabilityCheckMapper.selectPage(new Page<>(normalizePageNo(pageNo), normalizePageSize(pageSize)), wrapper);
        return PageResult.<SuitabilityCheck>builder()
                .records(page.getRecords())
                .total(page.getTotal())
                .pageNo(page.getCurrent())
                .pageSize(page.getSize())
                .build();
    }

    private long normalizePageNo(Integer pageNo) {
        return pageNo == null || pageNo < 1 ? 1 : pageNo;
    }

    private long normalizePageSize(Integer pageSize) {
        return pageSize == null || pageSize < 1 ? 10 : Math.min(pageSize, 200);
    }
}
