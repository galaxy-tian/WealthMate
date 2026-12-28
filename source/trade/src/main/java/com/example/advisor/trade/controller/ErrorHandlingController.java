package com.example.advisor.trade.controller;

import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.trade.dto.ErrorHandlingTaskQueryRequest;
import com.example.advisor.trade.dto.ErrorHandlingTaskResponse;
import com.example.advisor.trade.dto.ErrorReplaceFundRequest;
import com.example.advisor.trade.service.ErrorHandlingService;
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

import java.util.Map;

@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/error-tasks")
public class ErrorHandlingController {

    private final ErrorHandlingService errorHandlingService;

    @GetMapping
    public ApiResponse<PageResult<ErrorHandlingTaskResponse>> searchErrorTasks(@Valid ErrorHandlingTaskQueryRequest request) {
        return ApiResponse.ok(errorHandlingService.searchErrorTasks(request));
    }

    @PostMapping("/replace-fund")
    public ApiResponse<Void> replaceFund(@Valid @RequestBody ErrorReplaceFundRequest request) {
        errorHandlingService.replaceFund(request);
        return ApiResponse.ok(null);
    }

    @PostMapping("/{errorTaskId}/resubmit")
    public ApiResponse<Map<String, Long>> resubmit(
            @PathVariable @Min(value = 1, message = "errorTaskId must be greater than 0") Long errorTaskId) {
        return ApiResponse.ok(Map.of("orderId", errorHandlingService.resubmit(errorTaskId)));
    }
}
