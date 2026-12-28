package com.example.advisor.auth.controller;

import com.example.advisor.auth.dto.StatusUpdateRequest;
import com.example.advisor.auth.dto.SysMenuResponse;
import com.example.advisor.auth.dto.SysMenuSaveRequest;
import com.example.advisor.auth.service.SystemMenuService;
import com.example.advisor.common.api.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/system/menus")
public class SystemMenuController {

    private final SystemMenuService systemMenuService;

    @GetMapping("/tree")
    public ApiResponse<List<SysMenuResponse>> getMenuTree(@RequestParam(required = false) Integer status) {
        return ApiResponse.ok(systemMenuService.getMenuTree(status));
    }

    @GetMapping
    public ApiResponse<List<SysMenuResponse>> listMenus(@RequestParam(required = false) Integer status) {
        return ApiResponse.ok(systemMenuService.listMenus(status));
    }

    @PostMapping
    public ApiResponse<Long> createMenu(@Valid @RequestBody SysMenuSaveRequest request) {
        return ApiResponse.ok(systemMenuService.createMenu(request));
    }

    @PutMapping("/{id}")
    public ApiResponse<Void> updateMenu(@PathVariable Long id, @Valid @RequestBody SysMenuSaveRequest request) {
        systemMenuService.updateMenu(id, request);
        return ApiResponse.ok(null);
    }

    @PostMapping("/{id}/status")
    public ApiResponse<Void> updateStatus(@PathVariable Long id, @Valid @RequestBody StatusUpdateRequest request) {
        systemMenuService.updateStatus(id, request);
        return ApiResponse.ok(null);
    }
}
