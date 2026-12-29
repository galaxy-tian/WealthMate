package com.example.advisor.auth.service;

import com.example.advisor.auth.dto.StatusUpdateRequest;
import com.example.advisor.auth.dto.SysPermissionQueryRequest;
import com.example.advisor.auth.dto.SysPermissionSaveRequest;
import com.example.advisor.auth.entity.SysPermission;
import com.example.advisor.common.api.PageResult;

public interface SystemPermissionService {

    PageResult<SysPermission> searchPermissions(SysPermissionQueryRequest request);

    Long createPermission(SysPermissionSaveRequest request);

    void updatePermission(Long id, SysPermissionSaveRequest request);

    void updateStatus(Long id, StatusUpdateRequest request);
}
