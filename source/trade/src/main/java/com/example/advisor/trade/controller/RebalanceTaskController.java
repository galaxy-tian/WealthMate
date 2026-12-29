package com.example.advisor.trade.controller;

import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.trade.dto.RebalanceTaskActionRequest;
import com.example.advisor.trade.dto.RebalanceTaskCreateRequest;
import com.example.advisor.trade.dto.RebalanceTaskDiffResponse;
import com.example.advisor.trade.dto.RebalanceTaskDetailResponse;
import com.example.advisor.trade.dto.RebalanceTaskDetailItemResponse;
import com.example.advisor.trade.dto.RebalanceTaskQueryRequest;
import com.example.advisor.trade.dto.RebalanceTaskResponse;
import com.example.advisor.trade.dto.TradeOrderResponse;
import com.example.advisor.trade.service.RebalanceTaskService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/rebalance-tasks")
public class RebalanceTaskController {

    private final RebalanceTaskService rebalanceTaskService;

    @PostMapping
    public ApiResponse<Map<String, Long>> createTask(@Valid @RequestBody RebalanceTaskCreateRequest request) {
        return ApiResponse.ok(Map.of("taskId", rebalanceTaskService.createTask(request)));
    }

    @PutMapping("/{taskId}")
    public ApiResponse<Void> updateTask(
            @PathVariable @Min(value = 1, message = "taskId must be greater than 0") Long taskId,
            @Valid @RequestBody RebalanceTaskCreateRequest request) {
        rebalanceTaskService.updateTask(taskId, request);
        return ApiResponse.ok(null);
    }

    @GetMapping
    public ApiResponse<PageResult<RebalanceTaskResponse>> searchTasks(@Valid RebalanceTaskQueryRequest request) {
        return ApiResponse.ok(rebalanceTaskService.searchTasks(request));
    }

    @GetMapping("/{taskId}")
    public ApiResponse<RebalanceTaskDetailResponse> getTaskDetail(
            @PathVariable @Min(value = 1, message = "taskId must be greater than 0") Long taskId) {
        return ApiResponse.ok(rebalanceTaskService.getTaskDetail(taskId));
    }

    @PostMapping("/{taskId}/validate")
    public ApiResponse<Map<String, Object>> validateTask(
            @PathVariable @Min(value = 1, message = "taskId must be greater than 0") Long taskId) {
        return ApiResponse.ok(rebalanceTaskService.validateTask(taskId));
    }

    @PostMapping("/{taskId}/submit")
    public ApiResponse<Void> submitTask(
            @PathVariable @Min(value = 1, message = "taskId must be greater than 0") Long taskId,
            @RequestBody(required = false) RebalanceTaskActionRequest request) {
        rebalanceTaskService.submitTask(taskId, request);
        return ApiResponse.ok(null);
    }

    @PostMapping("/{taskId}/approve")
    public ApiResponse<Void> approveTask(
            @PathVariable @Min(value = 1, message = "taskId must be greater than 0") Long taskId,
            @RequestBody(required = false) RebalanceTaskActionRequest request) {
        rebalanceTaskService.approveTask(taskId, request);
        return ApiResponse.ok(null);
    }

    @PostMapping("/{taskId}/confirm")
    public ApiResponse<Void> confirmTask(
            @PathVariable @Min(value = 1, message = "taskId must be greater than 0") Long taskId,
            @RequestBody(required = false) RebalanceTaskActionRequest request) {
        rebalanceTaskService.confirmTask(taskId, request);
        return ApiResponse.ok(null);
    }

    @PostMapping("/{taskId}/reject")
    public ApiResponse<Void> rejectTask(
            @PathVariable @Min(value = 1, message = "taskId must be greater than 0") Long taskId,
            @RequestBody RebalanceTaskActionRequest request) {
        rebalanceTaskService.rejectTask(taskId, request);
        return ApiResponse.ok(null);
    }

    @PostMapping("/{taskId}/cancel")
    public ApiResponse<Void> cancelTask(
            @PathVariable @Min(value = 1, message = "taskId must be greater than 0") Long taskId,
            @RequestBody(required = false) RebalanceTaskActionRequest request) {
        rebalanceTaskService.cancelTask(taskId, request);
        return ApiResponse.ok(null);
    }

    @GetMapping("/{taskId}/details")
    public ApiResponse<List<RebalanceTaskDetailItemResponse>> listTaskDetails(
            @PathVariable @Min(value = 1, message = "taskId must be greater than 0") Long taskId) {
        return ApiResponse.ok(rebalanceTaskService.listTaskDetails(taskId));
    }

    @GetMapping("/{taskId}/diff")
    public ApiResponse<RebalanceTaskDiffResponse> getTaskDiff(
            @PathVariable @Min(value = 1, message = "taskId must be greater than 0") Long taskId) {
        return ApiResponse.ok(rebalanceTaskService.getTaskDiff(taskId));
    }

    @GetMapping("/{taskId}/trade-orders")
    public ApiResponse<List<TradeOrderResponse>> listTradeOrders(
            @PathVariable @Min(value = 1, message = "taskId must be greater than 0") Long taskId) {
        return ApiResponse.ok(rebalanceTaskService.listTradeOrders(taskId));
    }

    @PostMapping("/{taskId}/generate-orders")
    public ApiResponse<List<TradeOrderResponse>> generateOrders(
            @PathVariable @Min(value = 1, message = "taskId must be greater than 0") Long taskId) {
        return ApiResponse.ok(rebalanceTaskService.generateOrders(taskId));
    }
}
