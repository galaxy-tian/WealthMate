package com.example.advisor.factor.controller;

import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.factor.dto.FundFactorProfileResponse;
import com.example.advisor.factor.service.FactorValueService;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/funds")
public class FundFactorController {

    private final FactorValueService factorValueService;

    @GetMapping("/{fundId}/factors")
    public ApiResponse<List<FundFactorProfileResponse>> listFundFactors(
            @PathVariable @Min(value = 1, message = "fundId must be greater than 0") Long fundId) {
        return ApiResponse.ok(factorValueService.listFundFactors(fundId));
    }
}
