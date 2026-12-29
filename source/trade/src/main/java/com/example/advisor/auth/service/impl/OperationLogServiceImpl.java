package com.example.advisor.auth.service.impl;

import com.example.advisor.common.util.SearchText;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.advisor.auth.dto.OperationLogQueryRequest;
import com.example.advisor.auth.entity.SysOperationLog;
import com.example.advisor.auth.mapper.SysOperationLogMapper;
import com.example.advisor.auth.mapper.SysUserMapper;
import com.example.advisor.auth.service.OperationLogService;
import com.example.advisor.common.api.PageResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Slf4j
@Service
@RequiredArgsConstructor
public class OperationLogServiceImpl implements OperationLogService {

    private final SysOperationLogMapper sysOperationLogMapper;
    private final SysUserMapper sysUserMapper;

    @Override
    public PageResult<SysOperationLog> searchLogs(OperationLogQueryRequest request) {
        Page<SysOperationLog> page = sysOperationLogMapper.selectPage(
                new Page<>(request.getPageNo(), request.getPageSize()),
                buildQuery(request)
        );
        return PageResult.<SysOperationLog>builder()
                .records(page.getRecords())
                .total(page.getTotal())
                .pageNo(page.getCurrent())
                .pageSize(page.getSize())
                .build();
    }

    @Override
    public void record(SysOperationLog operationLog) {
        try {
            if (operationLog.getUserId() != null && sysUserMapper.selectById(operationLog.getUserId()) == null) {
                operationLog.setUserId(null);
            }
            sysOperationLogMapper.insert(operationLog);
        } catch (Exception ex) {
            // 操作日志不能反向影响业务接口，这里只记录自身失败原因。
            log.warn("记录操作日志失败", ex);
        }
    }

    private QueryWrapper<SysOperationLog> buildQuery(OperationLogQueryRequest request) {
        QueryWrapper<SysOperationLog> wrapper = new QueryWrapper<>();
        if (request.getUserId() != null) {
            wrapper.eq("user_id", request.getUserId());
        }
        if (StringUtils.hasText(request.getModule())) {
            wrapper.like("module", SearchText.likeLiteral(request.getModule()));
        }
        if (StringUtils.hasText(request.getOperation())) {
            wrapper.like("operation", SearchText.likeLiteral(request.getOperation()));
        }
        if (StringUtils.hasText(request.getResult())) {
            wrapper.eq("result", request.getResult());
        }
        if (request.getStartTime() != null) {
            wrapper.ge("created_at", request.getStartTime());
        }
        if (request.getEndTime() != null) {
            wrapper.le("created_at", request.getEndTime());
        }
        wrapper.orderByDesc("id");
        return wrapper;
    }
}
