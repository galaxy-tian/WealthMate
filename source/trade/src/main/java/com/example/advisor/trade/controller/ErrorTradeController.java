package com.example.advisor.trade.controller;

import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.trade.dto.ErrorTradeActionRequest;
import com.example.advisor.trade.dto.ErrorTradeCandidateResponse;
import com.example.advisor.trade.dto.ErrorTradeQueryRequest;
import com.example.advisor.trade.dto.ErrorTradeResponse;
import com.example.advisor.trade.dto.ValidationResultResponse;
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

import java.util.List;
import java.util.Map;

@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/error-trades")
public class ErrorTradeController {

    private final ErrorHandlingService errorHandlingService;

    @GetMapping
    public ApiResponse<PageResult<ErrorTradeResponse>> search(@Valid ErrorTradeQueryRequest request) {
        return ApiResponse.ok(errorHandlingService.searchErrorTrades(request));
    }

    @GetMapping("/{id}")
    public ApiResponse<ErrorTradeResponse> detail(
            @PathVariable @Min(value = 1, message = "id must be greater than 0") Long id) {
        return ApiResponse.ok(errorHandlingService.getErrorTradeDetail(id));
    }

    @GetMapping("/{id}/replacement-candidates")
    public ApiResponse<List<ErrorTradeCandidateResponse>> candidates(
            @PathVariable @Min(value = 1, message = "id must be greater than 0") Long id) {
        return ApiResponse.ok(errorHandlingService.listCandidates(id));
    }

    @PostMapping("/{id}/refresh-candidates")
    public ApiResponse<List<ErrorTradeCandidateResponse>> refreshCandidates(
            @PathVariable @Min(value = 1, message = "id must be greater than 0") Long id) {
        return ApiResponse.ok(errorHandlingService.refreshCandidates(id));
    }

    @PostMapping("/{id}/select-replacement")
    public ApiResponse<Void> selectReplacement(
            @PathVariable @Min(value = 1, message = "id must be greater than 0") Long id,
            @RequestBody ErrorTradeActionRequest request) {
        errorHandlingService.selectReplacement(id, request);
        return ApiResponse.ok(null);
    }

    @PostMapping("/{id}/validate")
    public ApiResponse<ValidationResultResponse> validate(
            @PathVariable @Min(value = 1, message = "id must be greater than 0") Long id,
            @RequestBody(required = false) ErrorTradeActionRequest request) {
        return ApiResponse.ok(errorHandlingService.validatePlan(id, request));
    }

    @PostMapping("/{id}/create-retry-order")
    public ApiResponse<Map<String, Long>> createRetryOrder(
            @PathVariable @Min(value = 1, message = "id must be greater than 0") Long id,
            @RequestBody(required = false) ErrorTradeActionRequest request) {
        return ApiResponse.ok(Map.of("orderId", errorHandlingService.createRetryOrder(id, request)));
    }

    @PostMapping("/{id}/resubmit")
    public ApiResponse<Map<String, Long>> resubmit(
            @PathVariable @Min(value = 1, message = "id must be greater than 0") Long id) {
        return ApiResponse.ok(Map.of("orderId", errorHandlingService.resubmitErrorTrade(id)));
    }

    @PostMapping("/{id}/analyze")
    public ApiResponse<Void> analyze(
            @PathVariable @Min(value = 1, message = "id must be greater than 0") Long id,
            @RequestBody(required = false) ErrorTradeActionRequest request) {
        errorHandlingService.analyze(id, request);
        return ApiResponse.ok(null);
    }

    @PostMapping("/{id}/resolve")
    public ApiResponse<Void> resolve(
            @PathVariable @Min(value = 1, message = "id must be greater than 0") Long id,
            @RequestBody ErrorTradeActionRequest request) {
        errorHandlingService.resolve(id, request);
        return ApiResponse.ok(null);
    }

    @PostMapping("/{id}/ignore")
    public ApiResponse<Void> ignore(
            @PathVariable @Min(value = 1, message = "id must be greater than 0") Long id,
            @RequestBody ErrorTradeActionRequest request) {
        errorHandlingService.ignore(id, request);
        return ApiResponse.ok(null);
    }

    @PostMapping("/{id}/close")
    public ApiResponse<Void> close(
            @PathVariable @Min(value = 1, message = "id must be greater than 0") Long id,
            @RequestBody ErrorTradeActionRequest request) {
        errorHandlingService.close(id, request);
        return ApiResponse.ok(null);
    }
}
