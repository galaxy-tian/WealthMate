package com.example.advisor.fund.controller;

import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.fund.dto.FundPoolAuditQueryRequest;
import com.example.advisor.fund.dto.FundPoolAuditRequest;
import com.example.advisor.fund.dto.FundPoolAuditResponse;
import com.example.advisor.fund.dto.FundPoolInRequest;
import com.example.advisor.fund.dto.FundPoolOutRequest;
import com.example.advisor.fund.dto.FundPoolQueryRequest;
import com.example.advisor.fund.dto.FundPoolResponse;
import com.example.advisor.fund.service.FundPoolService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequiredArgsConstructor
public class FundPoolController {

    private final FundPoolService fundPoolService;

    @GetMapping("/api/fund-pools")
    public ApiResponse<PageResult<FundPoolResponse>> searchPools(@Valid FundPoolQueryRequest request) {
        return ApiResponse.ok(fundPoolService.searchPools(request));
    }

    @GetMapping("/api/fund-pools/{id}")
    public ApiResponse<FundPoolResponse> getPool(@PathVariable @Min(value = 1, message = "id must be greater than 0") Long id) {
        return ApiResponse.ok(fundPoolService.getPool(id));
    }

    @PostMapping("/api/fund-pools/in")
    public ApiResponse<Long> applyIn(@Valid @RequestBody FundPoolInRequest request) {
        return ApiResponse.ok(fundPoolService.applyIn(request));
    }

    @PostMapping("/api/fund-pools/out")
    public ApiResponse<Long> applyOut(@Valid @RequestBody FundPoolOutRequest request) {
        return ApiResponse.ok(fundPoolService.applyOut(request));
    }

    @PostMapping("/api/fund-pools/{id}/audit")
    public ApiResponse<Void> audit(@PathVariable @Min(value = 1, message = "id must be greater than 0") Long id,
                                   @Valid @RequestBody FundPoolAuditRequest request) {
        fundPoolService.audit(id, request);
        return ApiResponse.ok(null);
    }

    @GetMapping("/api/fund-pool-audits")
    public ApiResponse<PageResult<FundPoolAuditResponse>> searchAudits(@Valid FundPoolAuditQueryRequest request) {
        return ApiResponse.ok(fundPoolService.searchAudits(request));
    }
}
