package com.example.advisor.fund.controller;

import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.fund.dto.ResearchBasketCreateRequest;
import com.example.advisor.fund.dto.ResearchBasketCreateResponse;
import com.example.advisor.fund.dto.ResearchBasketDetailResponse;
import com.example.advisor.fund.dto.ResearchBasketFundUpdateRequest;
import com.example.advisor.fund.dto.ResearchBasketListResponse;
import com.example.advisor.fund.service.ResearchBasketService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/research-baskets")
public class ResearchBasketController {

    private final ResearchBasketService researchBasketService;

    @PostMapping
    public ApiResponse<ResearchBasketCreateResponse> createBasket(@Valid @RequestBody ResearchBasketCreateRequest request) {
        return ApiResponse.ok(researchBasketService.createBasket(request));
    }

    @GetMapping
    public ApiResponse<PageResult<ResearchBasketListResponse>> searchBaskets(
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") @Min(value = 1, message = "pageNo must be greater than or equal to 1") long pageNo,
            @RequestParam(defaultValue = "10") @Min(value = 1, message = "pageSize must be greater than or equal to 1")
            @Max(value = 200, message = "pageSize must be less than or equal to 200") long pageSize) {
        return ApiResponse.ok(researchBasketService.searchBaskets(keyword, pageNo, pageSize));
    }

    @GetMapping("/{basketId}")
    public ApiResponse<ResearchBasketDetailResponse> getBasketDetail(
            @PathVariable @Min(value = 1, message = "basketId must be greater than 0") Long basketId) {
        return ApiResponse.ok(researchBasketService.getBasketDetail(basketId));
    }

    @PostMapping("/{basketId}/funds")
    public ApiResponse<ResearchBasketDetailResponse> addFunds(
            @PathVariable @Min(value = 1, message = "basketId must be greater than 0") Long basketId,
            @Valid @RequestBody ResearchBasketFundUpdateRequest request) {
        return ApiResponse.ok(researchBasketService.addFunds(basketId, request));
    }

    @DeleteMapping("/{basketId}/funds/{fundId}")
    public ApiResponse<ResearchBasketDetailResponse> removeFund(
            @PathVariable @Min(value = 1, message = "basketId must be greater than 0") Long basketId,
            @PathVariable @Min(value = 1, message = "fundId must be greater than 0") Long fundId) {
        return ApiResponse.ok(researchBasketService.removeFund(basketId, fundId));
    }
}
