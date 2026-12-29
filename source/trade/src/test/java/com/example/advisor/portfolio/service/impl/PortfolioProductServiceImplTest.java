package com.example.advisor.portfolio.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.portfolio.dto.PortfolioProductCreateRequest;
import com.example.advisor.portfolio.dto.PortfolioProductQueryRequest;
import com.example.advisor.portfolio.dto.PortfolioProductResponse;
import com.example.advisor.portfolio.entity.PortfolioProduct;
import com.example.advisor.portfolio.mapper.PortfolioProductMapper;
import com.example.advisor.portfolio.mapper.PortfolioProductRuleMapper;
import com.example.advisor.portfolio.mapper.PortfolioProductVersionMapper;
import com.example.advisor.portfolio.mapper.ProductRiskRuleMapper;
import com.example.advisor.portfolio.service.PortfolioHoldingService;
import com.example.advisor.portfolio.service.ProductApprovalService;
import com.example.advisor.portfolio.service.ProductPerformanceService;
import com.example.advisor.strategy.entity.Strategy;
import com.example.advisor.strategy.mapper.StrategyMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PortfolioProductServiceImplTest {

    @Mock
    private PortfolioProductMapper portfolioProductMapper;
    @Mock
    private StrategyMapper strategyMapper;
    @Mock
    private PortfolioHoldingService portfolioHoldingService;
    @Mock
    private ProductPerformanceService productPerformanceService;
    @Mock
    private ProductApprovalService productApprovalService;
    @Mock
    private ProductRiskRuleMapper productRiskRuleMapper;
    @Mock
    private PortfolioProductRuleMapper portfolioProductRuleMapper;
    @Mock
    private PortfolioProductVersionMapper portfolioProductVersionMapper;

    @InjectMocks
    private PortfolioProductServiceImpl portfolioProductService;

    @Test
    void createProductSuccess() {
        PortfolioProductCreateRequest request = new PortfolioProductCreateRequest();
        request.setProductCode(" PRODUCT_001 ");
        request.setProductName(" 验收组合产品 ");
        request.setRiskLevel("medium");
        request.setInvestPeriod("mid");
        request.setProductType("fund_index");
        request.setDescription(" 课程验收 ");

        when(portfolioProductMapper.selectCount(any())).thenReturn(0L);
        when(portfolioProductMapper.insert(any(PortfolioProduct.class))).thenAnswer(invocation -> {
            PortfolioProduct product = invocation.getArgument(0);
            product.setId(101L);
            return 1;
        });
        when(portfolioProductMapper.selectById(101L)).thenAnswer(invocation -> {
            PortfolioProduct product = new PortfolioProduct();
            product.setId(101L);
            product.setProductCode("PRODUCT_001");
            product.setProductName("验收组合产品");
            product.setStatus("DRAFT");
            product.setVersion(1);
            product.setCreatorName("运营经理");
            return product;
        });
        when(portfolioProductVersionMapper.selectCount(any())).thenReturn(0L);
        when(portfolioHoldingService.listHoldings(101L)).thenReturn(List.of());

        Long productId = portfolioProductService.createProduct(request);

        assertEquals(101L, productId);
        ArgumentCaptor<PortfolioProduct> captor = ArgumentCaptor.forClass(PortfolioProduct.class);
        verify(portfolioProductMapper).insert(captor.capture());
        PortfolioProduct saved = captor.getValue();
        assertEquals("PRODUCT_001", saved.getProductCode());
        assertEquals("验收组合产品", saved.getProductName());
        assertEquals("MEDIUM", saved.getRiskLevel());
        assertEquals("MID", saved.getInvestPeriod());
        assertEquals("FUND_INDEX", saved.getProductType());
        assertEquals("DRAFT", saved.getStatus());
        assertNotNull(saved.getDescription());
    }

    @Test
    void createProductDuplicateCodeThrowsBusinessException() {
        PortfolioProductCreateRequest request = new PortfolioProductCreateRequest();
        request.setProductCode("PRODUCT_001");
        request.setProductName("验收组合产品");
        request.setStrategyId(1L);
        request.setRiskLevel("MEDIUM");

        Strategy strategy = new Strategy();
        strategy.setId(1L);
        strategy.setStatus("ACTIVE");

        when(strategyMapper.selectById(1L)).thenReturn(strategy);
        when(portfolioProductMapper.selectCount(any())).thenReturn(1L);

        BusinessException exception = assertThrows(BusinessException.class, () -> portfolioProductService.createProduct(request));

        assertEquals(400, exception.getCode());
        verify(portfolioProductMapper, never()).insert((PortfolioProduct) any());
    }

    @Test
    void listProductSuccess() {
        PortfolioProduct product = new PortfolioProduct();
        product.setId(11L);
        product.setStatus("APPROVED");

        when(portfolioProductMapper.selectById(11L)).thenReturn(product);
        when(portfolioProductMapper.updateById(any(PortfolioProduct.class))).thenReturn(1);

        portfolioProductService.listProduct(11L);

        ArgumentCaptor<PortfolioProduct> captor = ArgumentCaptor.forClass(PortfolioProduct.class);
        verify(portfolioProductMapper, times(2)).updateById(captor.capture());
        assertEquals("LISTED", captor.getAllValues().get(1).getStatus());
    }

    @Test
    void suspendProductSuccess() {
        PortfolioProduct product = new PortfolioProduct();
        product.setId(12L);
        product.setStatus("LISTED");

        when(portfolioProductMapper.selectById(12L)).thenReturn(product);
        when(portfolioProductMapper.updateById(any(PortfolioProduct.class))).thenReturn(1);

        portfolioProductService.suspendProduct(12L);

        ArgumentCaptor<PortfolioProduct> captor = ArgumentCaptor.forClass(PortfolioProduct.class);
        verify(portfolioProductMapper, times(2)).updateById(captor.capture());
        assertEquals("SUSPENDED", captor.getAllValues().get(1).getStatus());
    }

    @Test
    void listProductWithInvalidStatusThrowsBusinessException() {
        PortfolioProduct product = new PortfolioProduct();
        product.setId(13L);
        product.setStatus("DRAFT");
        when(portfolioProductMapper.selectById(13L)).thenReturn(product);

        BusinessException exception = assertThrows(BusinessException.class, () -> portfolioProductService.listProduct(13L));

        assertEquals(400, exception.getCode());
        assertFalse(exception.getMessage().isBlank());
        verify(portfolioProductMapper, never()).updateById((PortfolioProduct) any());
    }

    @Test
    void searchProductsSuccess() {
        PortfolioProductQueryRequest request = new PortfolioProductQueryRequest();
        request.setPageNo(1);
        request.setPageSize(10);

        PortfolioProductResponse response = new PortfolioProductResponse();
        response.setProductId(1L);
        response.setProductCode("CSI300_ENHANCED_PRODUCT");
        response.setProductName("沪深300增强投顾组合");

        Page<PortfolioProductResponse> page = new Page<>(1, 10);
        page.setRecords(List.of(response));
        page.setTotal(1);

        when(portfolioProductMapper.selectProductPage(any(Page.class), any(PortfolioProductQueryRequest.class))).thenReturn(page);

        PageResult<PortfolioProductResponse> result = portfolioProductService.searchProducts(request);

        assertEquals(1, result.getTotal());
        assertEquals(1, result.getRecords().size());
        assertTrue(result.getRecords().get(0).getProductCode().contains("CSI300"));
    }
}
