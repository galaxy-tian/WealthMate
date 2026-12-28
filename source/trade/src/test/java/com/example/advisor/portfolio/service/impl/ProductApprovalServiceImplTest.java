package com.example.advisor.portfolio.service.impl;

import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.portfolio.dto.ProductApprovalDecisionRequest;
import com.example.advisor.portfolio.dto.ProductApprovalSubmitRequest;
import com.example.advisor.portfolio.dto.ProductRiskCheckResponse;
import com.example.advisor.portfolio.entity.PortfolioProduct;
import com.example.advisor.portfolio.entity.ProductApproval;
import com.example.advisor.portfolio.mapper.PortfolioProductMapper;
import com.example.advisor.portfolio.mapper.ProductApprovalMapper;
import com.example.advisor.portfolio.service.ProductRiskService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductApprovalServiceImplTest {

    @Mock
    private PortfolioProductMapper portfolioProductMapper;
    @Mock
    private ProductApprovalMapper productApprovalMapper;
    @Mock
    private ProductRiskService productRiskService;

    @InjectMocks
    private ProductApprovalServiceImpl productApprovalService;

    @Test
    void submitApprovalSuccess() {
        ProductApprovalSubmitRequest request = new ProductApprovalSubmitRequest();
        request.setProductId(1L);
        request.setOpinion("发起审核");

        PortfolioProduct product = new PortfolioProduct();
        product.setId(1L);
        product.setStatus("DRAFT");

        ProductRiskCheckResponse riskCheck = new ProductRiskCheckResponse();
        riskCheck.setProductId(1L);
        riskCheck.setPassed(true);

        when(portfolioProductMapper.selectById(1L)).thenReturn(product);
        when(productRiskService.checkProductRisk(1L)).thenReturn(riskCheck);
        when(productApprovalMapper.insert(any(ProductApproval.class))).thenAnswer(invocation -> {
            ProductApproval approval = invocation.getArgument(0);
            approval.setId(100L);
            return 1;
        });

        Long approvalId = productApprovalService.submitApproval(request);

        assertEquals(100L, approvalId);
        ArgumentCaptor<PortfolioProduct> productCaptor = ArgumentCaptor.forClass(PortfolioProduct.class);
        verify(portfolioProductMapper).updateById(productCaptor.capture());
        assertEquals("SUBMITTED", productCaptor.getValue().getStatus());
    }

    @Test
    void approveSuccess() {
        ProductApprovalDecisionRequest request = new ProductApprovalDecisionRequest();
        request.setApprovalId(101L);
        request.setDecision("APPROVED");
        request.setOpinion("审核通过");

        ProductApproval approval = new ProductApproval();
        approval.setId(101L);
        approval.setProductId(1L);
        approval.setStatus("PENDING");

        PortfolioProduct product = new PortfolioProduct();
        product.setId(1L);
        product.setStatus("PENDING_APPROVAL");

        when(productApprovalMapper.selectById(101L)).thenReturn(approval);
        when(portfolioProductMapper.selectById(1L)).thenReturn(product);

        productApprovalService.approve(request);

        ArgumentCaptor<ProductApproval> approvalCaptor = ArgumentCaptor.forClass(ProductApproval.class);
        verify(productApprovalMapper).updateById(approvalCaptor.capture());
        assertEquals("APPROVED", approvalCaptor.getValue().getStatus());
        assertNotNull(approvalCaptor.getValue().getApprovedAt());

        ArgumentCaptor<PortfolioProduct> productCaptor = ArgumentCaptor.forClass(PortfolioProduct.class);
        verify(portfolioProductMapper).updateById(productCaptor.capture());
        assertEquals("APPROVED", productCaptor.getValue().getStatus());
    }

    @Test
    void submitApprovalWithInvalidProductStatusThrowsBusinessException() {
        ProductApprovalSubmitRequest request = new ProductApprovalSubmitRequest();
        request.setProductId(1L);

        PortfolioProduct product = new PortfolioProduct();
        product.setId(1L);
        product.setStatus("LISTED");
        when(portfolioProductMapper.selectById(1L)).thenReturn(product);

        BusinessException exception = assertThrows(BusinessException.class, () -> productApprovalService.submitApproval(request));

        assertEquals(400, exception.getCode());
    }
}
