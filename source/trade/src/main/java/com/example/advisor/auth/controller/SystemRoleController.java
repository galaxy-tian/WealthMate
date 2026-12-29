package com.example.advisor.auth.controller;

import com.example.advisor.auth.dto.AssignMenusRequest;
import com.example.advisor.auth.dto.AssignPermissionsRequest;
import com.example.advisor.auth.dto.StatusUpdateRequest;
import com.example.advisor.auth.dto.SysRoleQueryRequest;
import com.example.advisor.auth.dto.SysRoleResponse;
import com.example.advisor.auth.dto.SysRoleSaveRequest;
import com.example.advisor.auth.service.SystemRoleService;
import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.common.api.PageResult;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/system/roles")
public class SystemRoleController {

    private final SystemRoleService systemRoleService;

    @GetMapping
    public ApiResponse<PageResult<SysRoleResponse>> searchRoles(@Valid SysRoleQueryRequest request) {
        return ApiResponse.ok(systemRoleService.searchRoles(request));
    }

    @GetMapping("/{id}")
    public ApiResponse<SysRoleResponse> getRole(@PathVariable Long id) {
        return ApiResponse.ok(systemRoleService.getRole(id));
    }

    @PostMapping
    public ApiResponse<Long> createRole(@Valid @RequestBody SysRoleSaveRequest request) {
        return ApiResponse.ok(systemRoleService.createRole(request));
    }

    @PutMapping("/{id}")
    public ApiResponse<Void> updateRole(@PathVariable Long id, @Valid @RequestBody SysRoleSaveRequest request) {
        systemRoleService.updateRole(id, request);
        return ApiResponse.ok(null);
    }

    @PostMapping("/{id}/status")
    public ApiResponse<Void> updateStatus(@PathVariable Long id, @Valid @RequestBody StatusUpdateRequest request) {
        systemRoleService.updateStatus(id, request);
        return ApiResponse.ok(null);
    }

    @PostMapping("/{id}/menus")
    public ApiResponse<Void> assignMenus(@PathVariable Long id, @Valid @RequestBody AssignMenusRequest request) {
        systemRoleService.assignMenus(id, request);
        return ApiResponse.ok(null);
    }

    @PostMapping("/{id}/permissions")
    public ApiResponse<Void> assignPermissions(@PathVariable Long id, @Valid @RequestBody AssignPermissionsRequest request) {
        systemRoleService.assignPermissions(id, request);
        return ApiResponse.ok(null);
    }
}
