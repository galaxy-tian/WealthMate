package com.example.advisor.suitability.controller;

import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.suitability.dto.SuitabilityCheckRequest;
import com.example.advisor.suitability.entity.SuitabilityCheck;
import com.example.advisor.suitability.service.SuitabilityCheckService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/suitability-checks")
public class SuitabilityCheckController {

    private final SuitabilityCheckService suitabilityCheckService;

    @PostMapping("/check")
    public ApiResponse<SuitabilityCheck> check(@RequestBody SuitabilityCheckRequest request) {
        return ApiResponse.ok(suitabilityCheckService.check(request));
    }

    @GetMapping
    public ApiResponse<PageResult<SuitabilityCheck>> searchChecks(@RequestParam(required = false) Long customerId,
                                                                  @RequestParam(required = false) Long productId,
                                                                  @RequestParam(required = false) String checkResult,
                                                                  @RequestParam(defaultValue = "1") Integer pageNo,
                                                                  @RequestParam(defaultValue = "10") Integer pageSize) {
        return ApiResponse.ok(suitabilityCheckService.searchChecks(customerId, productId, checkResult, pageNo, pageSize));
    }
}
