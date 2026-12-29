package com.example.advisor.portfolio.service;

import com.example.advisor.portfolio.dto.ProductApprovalDecisionRequest;
import com.example.advisor.portfolio.dto.ProductApprovalResponse;
import com.example.advisor.portfolio.dto.ProductApprovalSubmitRequest;

import java.util.List;

public interface ProductApprovalService {

    Long submitApproval(ProductApprovalSubmitRequest request);

    void approve(ProductApprovalDecisionRequest request);

    List<ProductApprovalResponse> listApprovals(Long productId);

    List<ProductApprovalResponse> listAudits(String status, String keyword);

    ProductApprovalResponse getAudit(Long approvalId);

    void approveAudit(Long approvalId, String opinion);

    void rejectAudit(Long approvalId, String opinion);
}
