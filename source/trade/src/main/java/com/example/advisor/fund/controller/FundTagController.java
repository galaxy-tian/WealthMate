package com.example.advisor.fund.controller;

import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.fund.dto.FundTagResponse;
import com.example.advisor.fund.service.FundTagService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/fund-tags")
public class FundTagController {

    private final FundTagService fundTagService;

    @GetMapping
    public ApiResponse<List<FundTagResponse>> listTags(@RequestParam(required = false) String tagType) {
        return ApiResponse.ok(fundTagService.listTags(tagType));
    }
}
