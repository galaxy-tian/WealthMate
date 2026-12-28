package com.example.advisor.auth.service;

import com.example.advisor.auth.dto.OperationLogQueryRequest;
import com.example.advisor.auth.entity.SysOperationLog;
import com.example.advisor.common.api.PageResult;

public interface OperationLogService {

    PageResult<SysOperationLog> searchLogs(OperationLogQueryRequest request);

    void record(SysOperationLog log);
}
