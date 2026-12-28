package com.example.advisor.auth.service;

import com.example.advisor.auth.dto.AssignMenusRequest;
import com.example.advisor.auth.dto.AssignPermissionsRequest;
import com.example.advisor.auth.dto.StatusUpdateRequest;
import com.example.advisor.auth.dto.SysRoleQueryRequest;
import com.example.advisor.auth.dto.SysRoleResponse;
import com.example.advisor.auth.dto.SysRoleSaveRequest;
import com.example.advisor.common.api.PageResult;

public interface SystemRoleService {

    PageResult<SysRoleResponse> searchRoles(SysRoleQueryRequest request);

    SysRoleResponse getRole(Long id);

    Long createRole(SysRoleSaveRequest request);

    void updateRole(Long id, SysRoleSaveRequest request);

    void updateStatus(Long id, StatusUpdateRequest request);

    void assignMenus(Long id, AssignMenusRequest request);

    void assignPermissions(Long id, AssignPermissionsRequest request);
}
