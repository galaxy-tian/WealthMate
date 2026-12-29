package com.example.advisor.portfolio.service.impl;

import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.fund.entity.Fund;
import com.example.advisor.fund.mapper.FundMapper;
import com.example.advisor.portfolio.dto.PortfolioHoldingItemRequest;
import com.example.advisor.portfolio.dto.PortfolioHoldingSaveRequest;
import com.example.advisor.portfolio.entity.PortfolioHolding;
import com.example.advisor.portfolio.entity.PortfolioProduct;
import com.example.advisor.portfolio.mapper.PortfolioHoldingMapper;
import com.example.advisor.portfolio.mapper.PortfolioProductMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PortfolioHoldingServiceImplTest {

    @Mock
    private PortfolioHoldingMapper portfolioHoldingMapper;
    @Mock
    private PortfolioProductMapper portfolioProductMapper;
    @Mock
    private FundMapper fundMapper;

    @InjectMocks
    private PortfolioHoldingServiceImpl portfolioHoldingService;

    @Test
    void saveHoldingsSuccess() {
        PortfolioHoldingSaveRequest request = new PortfolioHoldingSaveRequest();
        request.setProductId(1L);
        request.setHoldings(List.of(buildHoldingItem(1L, "1.0")));

        PortfolioProduct product = new PortfolioProduct();
        product.setId(1L);
        when(portfolioProductMapper.selectById(1L)).thenReturn(product);

        Fund fund = new Fund();
        fund.setId(1L);
        when(fundMapper.selectBatchIds(any())).thenReturn(List.of(fund));
        when(portfolioHoldingMapper.batchInsert(any())).thenReturn(1);

        portfolioHoldingService.saveHoldings(request);

        ArgumentCaptor<List<PortfolioHolding>> captor = ArgumentCaptor.forClass(List.class);
        verify(portfolioHoldingMapper).batchInsert(captor.capture());
        assertEquals(1, captor.getValue().size());
        assertEquals(0, BigDecimal.ONE.compareTo(captor.getValue().get(0).getTargetWeight()));
    }

    @Test
    void saveHoldingsWithWeightSumNotOneThrowsBusinessException() {
        PortfolioHoldingSaveRequest request = new PortfolioHoldingSaveRequest();
        request.setProductId(1L);
        request.setHoldings(List.of(buildHoldingItem(1L, "0.8")));

        PortfolioProduct product = new PortfolioProduct();
        product.setId(1L);
        when(portfolioProductMapper.selectById(1L)).thenReturn(product);

        BusinessException exception = assertThrows(BusinessException.class, () -> portfolioHoldingService.saveHoldings(request));

        assertEquals(400, exception.getCode());
        verify(portfolioHoldingMapper, never()).batchInsert(any());
    }

    @Test
    void saveHoldingsWithMissingFundThrowsBusinessException() {
        PortfolioHoldingSaveRequest request = new PortfolioHoldingSaveRequest();
        request.setProductId(1L);
        request.setHoldings(List.of(buildHoldingItem(999L, "1.0")));

        PortfolioProduct product = new PortfolioProduct();
        product.setId(1L);
        when(portfolioProductMapper.selectById(1L)).thenReturn(product);
        when(fundMapper.selectBatchIds(any())).thenReturn(List.of());

        BusinessException exception = assertThrows(BusinessException.class, () -> portfolioHoldingService.saveHoldings(request));

        assertEquals(400, exception.getCode());
    }

    private PortfolioHoldingItemRequest buildHoldingItem(Long fundId, String targetWeight) {
        PortfolioHoldingItemRequest item = new PortfolioHoldingItemRequest();
        item.setFundId(fundId);
        item.setTargetWeight(new BigDecimal(targetWeight));
        item.setMinWeight(new BigDecimal("0.8"));
        item.setMaxWeight(BigDecimal.ONE);
        item.setSortNo(1);
        return item;
    }
}
