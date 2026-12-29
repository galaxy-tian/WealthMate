package com.example.advisor.factor.controller;

import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.factor.dto.FactorBatchResultResponse;
import com.example.advisor.factor.dto.FactorValueBatchSaveRequest;
import com.example.advisor.factor.dto.FactorValueQueryRequest;
import com.example.advisor.factor.dto.FactorValueResponse;
import com.example.advisor.factor.service.FactorValueService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/factor-values")
public class FactorValueController {

    private final FactorValueService factorValueService;

    @GetMapping
    public ApiResponse<PageResult<FactorValueResponse>> searchFactorValues(@Valid FactorValueQueryRequest request) {
        return ApiResponse.ok(factorValueService.searchFactorValues(request));
    }

    @PostMapping("/batch")
    public ApiResponse<FactorBatchResultResponse> batchSave(@Valid @RequestBody FactorValueBatchSaveRequest request) {
        return ApiResponse.ok(factorValueService.batchSave(request));
    }
}
