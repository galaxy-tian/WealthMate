package com.example.advisor.portfolio.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.fund.entity.Fund;
import com.example.advisor.fund.mapper.FundMapper;
import com.example.advisor.portfolio.dto.PortfolioHoldingItemRequest;
import com.example.advisor.portfolio.dto.PortfolioHoldingResponse;
import com.example.advisor.portfolio.dto.PortfolioHoldingSaveRequest;
import com.example.advisor.portfolio.entity.PortfolioHolding;
import com.example.advisor.portfolio.mapper.PortfolioHoldingMapper;
import com.example.advisor.portfolio.mapper.PortfolioProductMapper;
import com.example.advisor.portfolio.service.PortfolioHoldingService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PortfolioHoldingServiceImpl implements PortfolioHoldingService {

    private final PortfolioHoldingMapper portfolioHoldingMapper;
    private final PortfolioProductMapper portfolioProductMapper;
    private final FundMapper fundMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveHoldings(PortfolioHoldingSaveRequest request) {
        portfolioProductMapper.checkInvestmentEditable(request.getProductId());
        assertProductExists(request.getProductId());
        if (CollectionUtils.isEmpty(request.getHoldings())) {
            throw new BusinessException(400, "holdings cannot be empty");
        }

        BigDecimal totalWeight = BigDecimal.ZERO;
        List<Long> fundIds = new ArrayList<>(request.getHoldings().size());
        for (PortfolioHoldingItemRequest holding : request.getHoldings()) {
            if (holding.getTargetWeight() == null || holding.getTargetWeight().compareTo(BigDecimal.ZERO) <= 0) {
                throw new BusinessException(400, "targetWeight must be greater than 0");
            }
            if (holding.getFundId() == null || holding.getTargetWeight().stripTrailingZeros().scale() > 6)
                throw new BusinessException(400, "请检查成分基金和权重，百分比最多保留四位小数");
            if ((holding.getMinWeight() != null && (holding.getMinWeight().signum() < 0 || holding.getMinWeight().compareTo(holding.getTargetWeight()) > 0))
                    || (holding.getMaxWeight() != null && (holding.getMaxWeight().compareTo(BigDecimal.ONE)>0 || holding.getMaxWeight().compareTo(holding.getTargetWeight()) < 0)))
                throw new BusinessException(400, "成分权重超出设置范围");
            totalWeight = totalWeight.add(holding.getTargetWeight());
            fundIds.add(holding.getFundId());
        }
        if (totalWeight.compareTo(BigDecimal.ONE) != 0) {
            throw new BusinessException(400, "产品成份权重之和必须等于1");
        }

        if (fundIds.stream().distinct().count() != fundIds.size()) {
            throw new BusinessException(400, "同一基金不能重复加入产品");
        }
        validateFundsExist(fundIds);

        portfolioHoldingMapper.delete(new LambdaQueryWrapper<PortfolioHolding>()
                .eq(PortfolioHolding::getProductId, request.getProductId()));

        List<PortfolioHolding> holdings = new ArrayList<>(request.getHoldings().size());
        for (PortfolioHoldingItemRequest requestItem : request.getHoldings()) {
            PortfolioHolding holding = new PortfolioHolding();
            holding.setProductId(request.getProductId());
            holding.setFundId(requestItem.getFundId());
            holding.setTargetWeight(requestItem.getTargetWeight());
            holding.setMinWeight(requestItem.getMinWeight());
            holding.setMaxWeight(requestItem.getMaxWeight());
            holding.setSortNo(requestItem.getSortNo());
            holdings.add(holding);
        }
        int insertCount = portfolioHoldingMapper.batchInsert(holdings);
        if (insertCount != holdings.size()) {
            throw new BusinessException(500, "组合产品成份保存失败");
        }
    }

    @Override
    public List<PortfolioHoldingResponse> listHoldings(Long productId) {
        assertProductExists(productId);
        return portfolioHoldingMapper.selectHoldingList(productId);
    }

    private void assertProductExists(Long productId) {
        if (portfolioProductMapper.selectById(productId) == null) {
            throw new BusinessException(404, "组合产品不存在");
        }
    }

    private void validateFundsExist(List<Long> fundIds) {
        List<Long> distinctFundIds = fundIds.stream()
                .collect(Collectors.collectingAndThen(Collectors.toCollection(LinkedHashSet::new), List::copyOf));
        List<Fund> funds = fundMapper.selectBatchIds(distinctFundIds);
        Set<Long> existingIds = funds.stream().map(Fund::getId).collect(Collectors.toSet());
        List<Long> missingIds = distinctFundIds.stream()
                .filter(fundId -> !existingIds.contains(fundId))
                .toList();
        if (!missingIds.isEmpty()) {
            throw new BusinessException(400, "部分基金不存在: " + missingIds);
        }
    }
}
