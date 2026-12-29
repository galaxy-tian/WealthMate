package com.example.advisor.factor.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.factor.entity.FactorDataSource;
import com.example.advisor.factor.mapper.FactorDataSourceMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/factor-data-sources")
public class FactorDataSourceController {

    private final FactorDataSourceMapper factorDataSourceMapper;

    @GetMapping
    public ApiResponse<PageResult<FactorDataSource>> listDataSources(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") long pageNo,
            @RequestParam(defaultValue = "20") long pageSize) {
        LambdaQueryWrapper<FactorDataSource> wrapper = new LambdaQueryWrapper<FactorDataSource>()
                .orderByAsc(FactorDataSource::getId);
        if (StringUtils.hasText(status)) {
            wrapper.eq(FactorDataSource::getStatus, status);
        }
        Page<FactorDataSource> page = factorDataSourceMapper.selectPage(new Page<>(pageNo, Math.min(pageSize, 100)), wrapper);
        return ApiResponse.ok(PageResult.<FactorDataSource>builder()
                .records(page.getRecords())
                .total(page.getTotal())
                .pageNo(page.getCurrent())
                .pageSize(page.getSize())
                .build());
    }
}
