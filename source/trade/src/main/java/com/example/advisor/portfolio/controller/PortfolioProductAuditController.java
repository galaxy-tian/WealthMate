package com.example.advisor.portfolio.controller;

import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.portfolio.dto.ProductApprovalResponse;
import com.example.advisor.portfolio.service.ProductApprovalService;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/portfolio-product-audits")
public class PortfolioProductAuditController {

    private final ProductApprovalService productApprovalService;

    @GetMapping
    public ApiResponse<List<ProductApprovalResponse>> listAudits(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String keyword) {
        return ApiResponse.ok(productApprovalService.listAudits(status, keyword));
    }

    @GetMapping("/{approvalId}")
    public ApiResponse<ProductApprovalResponse> getAudit(
            @PathVariable @Min(value = 1, message = "approvalId must be greater than 0") Long approvalId) {
        return ApiResponse.ok(productApprovalService.getAudit(approvalId));
    }

    @PostMapping("/{approvalId}/approve")
    public ApiResponse<Void> approveAudit(
            @PathVariable @Min(value = 1, message = "approvalId must be greater than 0") Long approvalId,
            @RequestBody(required = false) Map<String, String> body) {
        productApprovalService.approveAudit(approvalId, body == null ? null : body.get("opinion"));
        return ApiResponse.ok(null);
    }

    @PostMapping("/{approvalId}/reject")
    public ApiResponse<Void> rejectAudit(
            @PathVariable @Min(value = 1, message = "approvalId must be greater than 0") Long approvalId,
            @RequestBody(required = false) Map<String, String> body) {
        productApprovalService.rejectAudit(approvalId, body == null ? null : body.get("opinion"));
        return ApiResponse.ok(null);
    }
}
