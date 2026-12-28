package com.example.advisor.factor.controller;

import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.factor.dto.FactorStatusUpdateRequest;
import com.example.advisor.factor.dto.StyleFactorQueryRequest;
import com.example.advisor.factor.dto.StyleFactorResponse;
import com.example.advisor.factor.dto.StyleFactorSaveRequest;
import com.example.advisor.factor.service.StyleFactorService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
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
@RequestMapping("/api/style-factors")
public class StyleFactorController {

    private final StyleFactorService styleFactorService;

    @GetMapping
    public ApiResponse<PageResult<StyleFactorResponse>> searchStyleFactors(@Valid StyleFactorQueryRequest request) {
        return ApiResponse.ok(styleFactorService.searchStyleFactors(request));
    }

    @GetMapping("/{id}")
    public ApiResponse<StyleFactorResponse> getStyleFactor(@PathVariable @Min(value = 1, message = "id must be greater than 0") Long id) {
        return ApiResponse.ok(styleFactorService.getStyleFactor(id));
    }

    @PostMapping
    public ApiResponse<Long> createStyleFactor(@Valid @RequestBody StyleFactorSaveRequest request) {
        return ApiResponse.ok(styleFactorService.createStyleFactor(request));
    }

    @PutMapping("/{id}")
    public ApiResponse<Void> updateStyleFactor(@PathVariable @Min(value = 1, message = "id must be greater than 0") Long id,
                                               @Valid @RequestBody StyleFactorSaveRequest request) {
        styleFactorService.updateStyleFactor(id, request);
        return ApiResponse.ok(null);
    }

    @PostMapping("/{id}/status")
    public ApiResponse<Void> updateStatus(@PathVariable @Min(value = 1, message = "id must be greater than 0") Long id,
                                          @Valid @RequestBody FactorStatusUpdateRequest request) {
        styleFactorService.updateStatus(id, request.getStatus());
        return ApiResponse.ok(null);
    }

    @PostMapping("/{id}/calculate")
    public ApiResponse<com.example.advisor.factor.dto.FactorBatchResultResponse> calculate(
            @PathVariable @Min(value = 1, message = "id must be greater than 0") Long id) {
        return ApiResponse.ok(styleFactorService.calculateStyleFactor(id));
    }
}
