package com.example.advisor.trade.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.trade.entity.RebalanceApprovalLog;
import com.example.advisor.trade.mapper.RebalanceApprovalLogMapper;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/rebalance-approvals")
public class RebalanceApprovalController {

    private final RebalanceApprovalLogMapper approvalLogMapper;

    @GetMapping
    public ApiResponse<PageResult<RebalanceApprovalLog>> searchApprovals(
            @RequestParam(required = false) Long taskId,
            @RequestParam(defaultValue = "1") @Min(1) long pageNo,
            @RequestParam(defaultValue = "10") @Min(1) @Max(200) long pageSize) {
        LambdaQueryWrapper<RebalanceApprovalLog> wrapper = new LambdaQueryWrapper<>();
        if (taskId != null) {
            wrapper.eq(RebalanceApprovalLog::getTaskId, taskId);
        }
        wrapper.orderByDesc(RebalanceApprovalLog::getApprovalTime).orderByDesc(RebalanceApprovalLog::getId);
        Page<RebalanceApprovalLog> page = approvalLogMapper.selectPage(new Page<>(pageNo, pageSize), wrapper);
        return ApiResponse.ok(PageResult.<RebalanceApprovalLog>builder()
                .records(page.getRecords())
                .total(page.getTotal())
                .pageNo(page.getCurrent())
                .pageSize(page.getSize())
                .build());
    }

    @GetMapping("/{approvalId}")
    public ApiResponse<RebalanceApprovalLog> getApproval(@PathVariable @Min(1) Long approvalId) {
        RebalanceApprovalLog log = approvalLogMapper.selectById(approvalId);
        if (log == null) {
            throw new BusinessException(404, "审批记录不存在");
        }
        return ApiResponse.ok(log);
    }
}
