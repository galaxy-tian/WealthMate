package com.example.advisor.portfolio.controller;

import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.portfolio.dto.ProductApprovalDecisionRequest;
import com.example.advisor.portfolio.dto.ProductApprovalResponse;
import com.example.advisor.portfolio.dto.ProductApprovalSubmitRequest;
import com.example.advisor.portfolio.service.ProductApprovalService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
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
@RequestMapping("/api/product-approvals")
public class ProductApprovalController {

    private final ProductApprovalService productApprovalService;

    @PostMapping("/submit")
    public ApiResponse<Map<String, Long>> submitApproval(@Valid @RequestBody ProductApprovalSubmitRequest request) {
        return ApiResponse.ok(Map.of("approvalId", productApprovalService.submitApproval(request)));
    }

    @PostMapping("/decision")
    public ApiResponse<Void> approve(@Valid @RequestBody ProductApprovalDecisionRequest request) {
        productApprovalService.approve(request);
        return ApiResponse.ok(null);
    }

    @GetMapping
    public ApiResponse<List<ProductApprovalResponse>> listApprovals(
            @RequestParam @Min(value = 1, message = "productId must be greater than 0") Long productId) {
        return ApiResponse.ok(productApprovalService.listApprovals(productId));
    }
}
