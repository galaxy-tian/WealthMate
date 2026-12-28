package com.example.advisor.auth.controller;

import com.example.advisor.auth.dto.AssignRolesRequest;
import com.example.advisor.auth.dto.StatusUpdateRequest;
import com.example.advisor.auth.dto.SysUserQueryRequest;
import com.example.advisor.auth.dto.SysUserResponse;
import com.example.advisor.auth.dto.SysUserSaveRequest;
import com.example.advisor.auth.service.SystemUserService;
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
@RequestMapping("/api/system/users")
public class SystemUserController {

    private final SystemUserService systemUserService;

    @GetMapping
    public ApiResponse<PageResult<SysUserResponse>> searchUsers(@Valid SysUserQueryRequest request) {
        return ApiResponse.ok(systemUserService.searchUsers(request));
    }

    @GetMapping("/{id}")
    public ApiResponse<SysUserResponse> getUser(@PathVariable Long id) {
        return ApiResponse.ok(systemUserService.getUser(id));
    }

    @PostMapping
    public ApiResponse<Long> createUser(@Valid @RequestBody SysUserSaveRequest request) {
        return ApiResponse.ok(systemUserService.createUser(request));
    }

    @PutMapping("/{id}")
    public ApiResponse<Void> updateUser(@PathVariable Long id, @Valid @RequestBody SysUserSaveRequest request) {
        systemUserService.updateUser(id, request);
        return ApiResponse.ok(null);
    }

    @PostMapping("/{id}/status")
    public ApiResponse<Void> updateStatus(@PathVariable Long id, @Valid @RequestBody StatusUpdateRequest request) {
        systemUserService.updateStatus(id, request);
        return ApiResponse.ok(null);
    }

    @PostMapping("/{id}/roles")
    public ApiResponse<Void> assignRoles(@PathVariable Long id, @Valid @RequestBody AssignRolesRequest request) {
        systemUserService.assignRoles(id, request);
        return ApiResponse.ok(null);
    }
}
