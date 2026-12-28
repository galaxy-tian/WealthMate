package com.example.advisor.auth.service;

import com.example.advisor.auth.dto.AssignRolesRequest;
import com.example.advisor.auth.dto.StatusUpdateRequest;
import com.example.advisor.auth.dto.SysUserQueryRequest;
import com.example.advisor.auth.dto.SysUserResponse;
import com.example.advisor.auth.dto.SysUserSaveRequest;
import com.example.advisor.common.api.PageResult;

public interface SystemUserService {

    PageResult<SysUserResponse> searchUsers(SysUserQueryRequest request);

    SysUserResponse getUser(Long id);

    Long createUser(SysUserSaveRequest request);

    void updateUser(Long id, SysUserSaveRequest request);

    void updateStatus(Long id, StatusUpdateRequest request);

    void assignRoles(Long id, AssignRolesRequest request);
}
