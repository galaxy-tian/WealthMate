package com.example.advisor.auth.controller;

import com.example.advisor.auth.dto.StatusUpdateRequest;
import com.example.advisor.auth.dto.SysPermissionQueryRequest;
import com.example.advisor.auth.dto.SysPermissionSaveRequest;
import com.example.advisor.auth.entity.SysPermission;
import com.example.advisor.auth.service.SystemPermissionService;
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
@RequestMapping("/api/system/permissions")
public class SystemPermissionController {

    private final SystemPermissionService systemPermissionService;

    @GetMapping
    public ApiResponse<PageResult<SysPermission>> searchPermissions(@Valid SysPermissionQueryRequest request) {
        return ApiResponse.ok(systemPermissionService.searchPermissions(request));
    }

    @PostMapping
    public ApiResponse<Long> createPermission(@Valid @RequestBody SysPermissionSaveRequest request) {
        return ApiResponse.ok(systemPermissionService.createPermission(request));
    }

    @PutMapping("/{id}")
    public ApiResponse<Void> updatePermission(@PathVariable Long id, @Valid @RequestBody SysPermissionSaveRequest request) {
        systemPermissionService.updatePermission(id, request);
        return ApiResponse.ok(null);
    }

    @PostMapping("/{id}/status")
    public ApiResponse<Void> updateStatus(@PathVariable Long id, @Valid @RequestBody StatusUpdateRequest request) {
        systemPermissionService.updateStatus(id, request);
        return ApiResponse.ok(null);
    }
}
