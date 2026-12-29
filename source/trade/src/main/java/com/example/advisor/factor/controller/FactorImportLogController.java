package com.example.advisor.factor.controller;

import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.factor.dto.FactorImportLogQueryRequest;
import com.example.advisor.factor.dto.FactorImportLogResponse;
import com.example.advisor.factor.service.FactorImportService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/factor-import-logs")
public class FactorImportLogController {

    private final FactorImportService factorImportService;

    @GetMapping
    public ApiResponse<PageResult<FactorImportLogResponse>> searchLogs(@Valid FactorImportLogQueryRequest request) {
        return ApiResponse.ok(factorImportService.searchLogs(request));
    }

    @GetMapping("/{id}")
    public ApiResponse<FactorImportLogResponse> getLog(@PathVariable @Min(value = 1, message = "id must be greater than 0") Long id) {
        return ApiResponse.ok(factorImportService.getLog(id));
    }
}
