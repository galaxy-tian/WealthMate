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
import com.example.advisor.suitability.support.RiskLevelComparator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SuitabilityCheckServiceImplTest {

    @Mock
    private CustomerMapper customerMapper;
    @Mock
    private PortfolioProductMapper portfolioProductMapper;
    @Mock
    private SuitabilityCheckMapper suitabilityCheckMapper;

    private SuitabilityCheckServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new SuitabilityCheckServiceImpl(
                customerMapper,
                portfolioProductMapper,
                suitabilityCheckMapper,
                new RiskLevelComparator());
    }

    @Test
    void passWhenCustomerRiskCoversProductRisk() {
        when(customerMapper.selectById(1L)).thenReturn(customer(1L, "R4"));
        when(portfolioProductMapper.selectById(10L)).thenReturn(product(10L, "R3"));

        SuitabilityCheck result = service.check(request(1L, 10L, null));

        assertEquals("PASS", result.getCheckResult());
        assertEquals(0, result.getConfirmRequired());
        assertEquals(0, result.getCustomerConfirmed());
        assertEquals("R4", result.getCustomerRiskLevel());
        assertEquals("R3", result.getProductRiskLevel());
        assertNotNull(result.getCheckedAt());
        verify(suitabilityCheckMapper).insert(result);
    }

    @Test
    void requireConfirmationWhenProductRiskIsHigher() {
        when(customerMapper.selectById(1L)).thenReturn(customer(1L, "R2"));
        when(portfolioProductMapper.selectById(10L)).thenReturn(product(10L, "R4"));

        SuitabilityCheck result = service.check(request(1L, 10L, false));

        assertEquals("CONFIRM_REQUIRED", result.getCheckResult());
        assertEquals("客户风险等级低于组合产品风险等级", result.getMismatchReason());
        assertEquals(1, result.getConfirmRequired());
        assertEquals(0, result.getCustomerConfirmed());
        verify(suitabilityCheckMapper).insert(result);
    }

    @Test
    void confirmedMismatchPassesButKeepsMismatchEvidence() {
        when(customerMapper.selectById(1L)).thenReturn(customer(1L, "LOW"));
        when(portfolioProductMapper.selectById(10L)).thenReturn(product(10L, "HIGH"));

        SuitabilityCheck result = service.check(request(1L, 10L, true));

        assertEquals("PASS", result.getCheckResult());
        assertEquals(1, result.getConfirmRequired());
        assertEquals(1, result.getCustomerConfirmed());
        assertEquals("客户风险等级低于组合产品风险等级", result.getMismatchReason());
    }

    @Test
    void rejectMissingCustomerAndProductInputs() {
        BusinessException missingCustomer = assertThrows(BusinessException.class,
                () -> service.check(request(null, 10L, null)));
        assertEquals(400, missingCustomer.getCode());

        BusinessException missingProduct = assertThrows(BusinessException.class,
                () -> service.check(request(1L, null, null)));
        assertEquals(400, missingProduct.getCode());
    }

    @Test
    void rejectUnknownCustomerOrProduct() {
        when(customerMapper.selectById(1L)).thenReturn(null);
        BusinessException unknownCustomer = assertThrows(BusinessException.class,
                () -> service.check(request(1L, 10L, null)));
        assertEquals(404, unknownCustomer.getCode());

        when(customerMapper.selectById(2L)).thenReturn(customer(2L, "R3"));
        when(portfolioProductMapper.selectById(20L)).thenReturn(null);
        BusinessException unknownProduct = assertThrows(BusinessException.class,
                () -> service.check(request(2L, 20L, null)));
        assertEquals(404, unknownProduct.getCode());
    }

    @Test
    void searchChecksNormalizesPaginationAndReturnsMapperPage() {
        SuitabilityCheck row = new SuitabilityCheck();
        row.setId(99L);
        row.setCustomerId(1L);
        Page<SuitabilityCheck> page = new Page<>(1, 10, 1);
        page.setRecords(List.of(row));
        when(suitabilityCheckMapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);

        PageResult<SuitabilityCheck> result = service.searchChecks(1L, 10L, "PASS", 0, 999);

        assertEquals(1L, result.getPageNo());
        assertEquals(10L, result.getPageSize());
        assertEquals(1L, result.getTotal());
        assertSame(row, result.getRecords().get(0));
        ArgumentCaptor<Page<SuitabilityCheck>> pageCaptor = ArgumentCaptor.forClass(Page.class);
        verify(suitabilityCheckMapper).selectPage(pageCaptor.capture(), any(LambdaQueryWrapper.class));
        assertEquals(1L, pageCaptor.getValue().getCurrent());
        assertEquals(200L, pageCaptor.getValue().getSize());
    }

    private SuitabilityCheckRequest request(Long customerId, Long productId, Boolean confirmed) {
        SuitabilityCheckRequest request = new SuitabilityCheckRequest();
        request.setCustomerId(customerId);
        request.setProductId(productId);
        request.setCustomerConfirmed(confirmed);
        return request;
    }

    private Customer customer(Long id, String riskLevel) {
        Customer customer = new Customer();
        customer.setId(id);
        customer.setRiskLevel(riskLevel);
        return customer;
    }

    private PortfolioProduct product(Long id, String riskLevel) {
        PortfolioProduct product = new PortfolioProduct();
        product.setId(id);
        product.setRiskLevel(riskLevel);
        return product;
    }
}
