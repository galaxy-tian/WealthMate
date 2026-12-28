package com.example.advisor.auth.controller;

import com.example.advisor.auth.dto.StatusUpdateRequest;
import com.example.advisor.auth.dto.SysDictQueryRequest;
import com.example.advisor.auth.dto.SysDictSaveRequest;
import com.example.advisor.auth.entity.SysDict;
import com.example.advisor.auth.service.SystemDictService;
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

import java.util.List;

@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/system/dicts")
public class SystemDictController {

    private final SystemDictService systemDictService;

    @GetMapping
    public ApiResponse<PageResult<SysDict>> searchDicts(@Valid SysDictQueryRequest request) {
        return ApiResponse.ok(systemDictService.searchDicts(request));
    }

    @GetMapping("/type/{dictType}")
    public ApiResponse<List<SysDict>> listByType(@PathVariable String dictType) {
        return ApiResponse.ok(systemDictService.listByType(dictType));
    }

    @PostMapping
    public ApiResponse<Long> createDict(@Valid @RequestBody SysDictSaveRequest request) {
        return ApiResponse.ok(systemDictService.createDict(request));
    }

    @PutMapping("/{id}")
    public ApiResponse<Void> updateDict(@PathVariable Long id, @Valid @RequestBody SysDictSaveRequest request) {
        systemDictService.updateDict(id, request);
        return ApiResponse.ok(null);
    }

    @PostMapping("/{id}/status")
    public ApiResponse<Void> updateStatus(@PathVariable Long id, @Valid @RequestBody StatusUpdateRequest request) {
        systemDictService.updateStatus(id, request);
        return ApiResponse.ok(null);
    }
}
