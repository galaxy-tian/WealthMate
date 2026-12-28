package com.example.advisor.agreement.controller;

import com.example.advisor.agreement.dto.AgreementSignRequest;
import com.example.advisor.agreement.entity.InvestmentAgreement;
import com.example.advisor.agreement.service.AgreementService;
import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.common.api.PageResult;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/investment-agreements")
public class InvestmentAgreementController {

    private final AgreementService agreementService;

    @PostMapping("/sign")
    public ApiResponse<InvestmentAgreement> signAgreement(@RequestBody AgreementSignRequest request) {
        return ApiResponse.ok(agreementService.signAgreement(request));
    }

    @PostMapping("/{agreementId}/revoke")
    public ApiResponse<Void> revokeAgreement(@PathVariable Long agreementId) {
        agreementService.revokeAgreement(agreementId);
        return ApiResponse.ok(null);
    }

    @PostMapping("/{agreementId}/terminate")
    public ApiResponse<Void> terminateAgreement(@PathVariable Long agreementId) {
        agreementService.terminateAgreement(agreementId);
        return ApiResponse.ok(null);
    }

    @GetMapping
    public ApiResponse<PageResult<InvestmentAgreement>> searchAgreements(@RequestParam(required = false) Long customerId,
                                                                         @RequestParam(required = false) Long productId,
                                                                         @RequestParam(required = false) String status,
                                                                         @RequestParam(defaultValue = "1") Integer pageNo,
                                                                         @RequestParam(defaultValue = "10") Integer pageSize) {
        return ApiResponse.ok(agreementService.searchAgreements(customerId, productId, status, pageNo, pageSize));
    }
}
