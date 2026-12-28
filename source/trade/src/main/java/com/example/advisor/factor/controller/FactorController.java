package com.example.advisor.factor.controller;

import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.factor.dto.DerivedFactorCalculateRequest;
import com.example.advisor.factor.dto.DerivedFactorCreateRequest;
import com.example.advisor.factor.dto.DerivedFactorItemResponse;
import com.example.advisor.factor.dto.DerivedFactorItemsUpdateRequest;
import com.example.advisor.factor.dto.FactorBatchResultResponse;
import com.example.advisor.factor.dto.FactorChartResponse;
import com.example.advisor.factor.dto.FactorCreateRequest;
import com.example.advisor.factor.dto.FactorDistributionResponse;
import com.example.advisor.factor.dto.FactorValueQueryRequest;
import com.example.advisor.factor.dto.FactorValueResponse;
import com.example.advisor.factor.dto.FactorQueryRequest;
import com.example.advisor.factor.dto.FactorResponse;
import com.example.advisor.factor.service.FactorImportService;
import com.example.advisor.factor.service.FactorService;
import com.example.advisor.factor.service.FactorValueService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/factors")
public class FactorController {

    private final FactorService factorService;
    private final FactorImportService factorImportService;
    private final FactorValueService factorValueService;

    @GetMapping
    public ApiResponse<PageResult<FactorResponse>> searchFactors(@Valid FactorQueryRequest request) {
        return ApiResponse.ok(factorService.searchFactors(request));
    }

    @GetMapping("/{factorId}")
    public ApiResponse<FactorResponse> getFactorDetail(
            @PathVariable @Min(value = 1, message = "factorId must be greater than 0") Long factorId) {
        return ApiResponse.ok(factorService.getFactorDetail(factorId));
    }

    @GetMapping("/{factorId}/values")
    public ApiResponse<PageResult<FactorValueResponse>> getFactorValues(
            @PathVariable @Min(value = 1, message = "factorId must be greater than 0") Long factorId,
            @Valid FactorValueQueryRequest request) {
        request.setFactorId(factorId);
        return ApiResponse.ok(factorValueService.searchFactorValues(request));
    }

    @PostMapping
    public ApiResponse<Map<String, Long>> createFactor(@Valid @RequestBody FactorCreateRequest request) {
        return ApiResponse.ok(Map.of("factorId", factorService.createFactor(request)));
    }

    @PostMapping("/derived")
    public ApiResponse<Map<String, Long>> createDerivedFactor(@Valid @RequestBody DerivedFactorCreateRequest request) {
        return ApiResponse.ok(Map.of("factorId", factorService.createDerivedFactor(request)));
    }

    @PostMapping("/import")
    public ApiResponse<FactorBatchResultResponse> importFactors(@RequestParam("file") MultipartFile file,
                                                                @RequestParam(required = false) Long createdBy) {
        return ApiResponse.ok(factorImportService.importCsv(file, createdBy));
    }

    @GetMapping("/{factorId}/derived-items")
    public ApiResponse<List<DerivedFactorItemResponse>> listDerivedItems(
            @PathVariable @Min(value = 1, message = "factorId must be greater than 0") Long factorId) {
        return ApiResponse.ok(factorService.listDerivedItems(factorId));
    }

    @PostMapping("/{factorId}/calculate")
    public ApiResponse<FactorBatchResultResponse> calculateDerivedFactor(
            @PathVariable @Min(value = 1, message = "factorId must be greater than 0") Long factorId,
            @Valid @RequestBody DerivedFactorCalculateRequest request) {
        return ApiResponse.ok(factorService.calculateDerivedFactor(factorId, request));
    }

    @org.springframework.web.bind.annotation.PutMapping("/{factorId}/derived-items")
    public ApiResponse<Void> updateDerivedItems(
            @PathVariable @Min(value = 1, message = "factorId must be greater than 0") Long factorId,
            @Valid @RequestBody DerivedFactorItemsUpdateRequest request) {
        factorService.updateDerivedItems(factorId, request);
        return ApiResponse.ok(null);
    }

    @GetMapping("/{factorId}/chart")
    public ApiResponse<FactorChartResponse> getFactorChart(
            @PathVariable @Min(value = 1, message = "factorId must be greater than 0") Long factorId,
            @RequestParam String targetType,
            @RequestParam Long targetId,
            @RequestParam(required = false) LocalDate startDate,
            @RequestParam(required = false) LocalDate endDate,
            @RequestParam(required = false) Integer days) {
        return ApiResponse.ok(factorValueService.getFactorChart(factorId, targetType, targetId, startDate, endDate, days));
    }

    @GetMapping("/{factorId}/distribution")
    public ApiResponse<FactorDistributionResponse> getFactorDistribution(
            @PathVariable @Min(value = 1, message = "factorId must be greater than 0") Long factorId,
            @RequestParam(required = false) String targetType,
            @RequestParam(required = false) LocalDate valueDate,
            @RequestParam(required = false) Integer bucketCount) {
        return ApiResponse.ok(factorValueService.getFactorDistribution(factorId, targetType, valueDate, bucketCount));
    }
}
