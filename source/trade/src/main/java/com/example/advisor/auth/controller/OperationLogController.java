package com.example.advisor.auth.controller;

import com.example.advisor.auth.dto.OperationLogQueryRequest;
import com.example.advisor.auth.entity.SysOperationLog;
import com.example.advisor.auth.service.OperationLogService;
import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.common.api.PageResult;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/system/operation-logs")
public class OperationLogController {

    private final OperationLogService operationLogService;

    @GetMapping
    public ApiResponse<PageResult<SysOperationLog>> searchLogs(@Valid OperationLogQueryRequest request) {
        return ApiResponse.ok(operationLogService.searchLogs(request));
    }
}
