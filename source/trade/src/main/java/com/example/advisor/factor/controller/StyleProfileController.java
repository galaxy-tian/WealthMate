package com.example.advisor.factor.controller;

import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.factor.dto.FactorBatchResultResponse;
import com.example.advisor.factor.dto.FundStyleProfileResponse;
import com.example.advisor.factor.dto.StyleProfileQueryRequest;
import com.example.advisor.factor.service.StyleProfileService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@Validated
@RestController
@RequiredArgsConstructor
public class StyleProfileController {

    private final StyleProfileService styleProfileService;

    @GetMapping("/api/funds/{fundId}/style-profile")
    public ApiResponse<FundStyleProfileResponse> getFundProfile(@PathVariable @Min(1) Long fundId) {
        return ApiResponse.ok(styleProfileService.getFundProfile(fundId));
    }

    @GetMapping("/api/style-profiles")
    public ApiResponse<PageResult<FundStyleProfileResponse>> listProfiles(@Valid StyleProfileQueryRequest request) {
        return ApiResponse.ok(styleProfileService.listProfiles(request));
    }

    @PostMapping("/api/style-profiles/calculate")
    public ApiResponse<FactorBatchResultResponse> calculate(@RequestParam(required = false)
                                                            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate profileDate) {
        return ApiResponse.ok(styleProfileService.calculateProfiles(profileDate == null ? LocalDate.now() : profileDate));
    }
}
