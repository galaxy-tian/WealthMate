package com.example.advisor.factor.controller;

import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.factor.dto.DerivedFactorCalculateRequest;
import com.example.advisor.factor.dto.DerivedFactorCalculationResponse;
import com.example.advisor.factor.dto.DerivedFactorCreateRequest;
import com.example.advisor.factor.dto.DerivedFactorPreviewResponse;
import com.example.advisor.factor.dto.DerivedFactorQueryRequest;
import com.example.advisor.factor.dto.DerivedFactorResponse;
import com.example.advisor.factor.dto.DerivedFactorResultQueryRequest;
import com.example.advisor.factor.dto.DerivedFactorResultResponse;
import com.example.advisor.factor.dto.FactorBatchResultResponse;
import com.example.advisor.factor.service.DerivedFactorService;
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

import java.util.List;
import java.util.Map;

@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/derived-factors")
public class DerivedFactorController {

    private final DerivedFactorService derivedFactorService;

    @GetMapping
    public ApiResponse<PageResult<DerivedFactorResponse>> list(@Valid DerivedFactorQueryRequest request) {
        return ApiResponse.ok(derivedFactorService.search(request));
    }

    @PostMapping
    public ApiResponse<Map<String, Long>> create(@Valid @RequestBody DerivedFactorCreateRequest request) {
        return ApiResponse.ok(Map.of("derivedFactorId", derivedFactorService.create(request)));
    }

    @PutMapping("/{id}")
    public ApiResponse<Void> update(@PathVariable @Min(1) Long id, @Valid @RequestBody DerivedFactorCreateRequest request) {
        derivedFactorService.update(id, request);
        return ApiResponse.ok(null);
    }

    @GetMapping("/{id}")
    public ApiResponse<DerivedFactorResponse> detail(@PathVariable @Min(1) Long id) {
        return ApiResponse.ok(derivedFactorService.getDetail(id));
    }

    @PostMapping("/preview")
    public ApiResponse<DerivedFactorPreviewResponse> preview(@Valid @RequestBody DerivedFactorCreateRequest request) {
        return ApiResponse.ok(derivedFactorService.preview(request));
    }

    @PostMapping("/validate")
    public ApiResponse<Void> validate(@Valid @RequestBody DerivedFactorCreateRequest request) {
        derivedFactorService.validate(request, null);
        return ApiResponse.ok(null);
    }

    @PostMapping("/{id}/calculate")
    public ApiResponse<FactorBatchResultResponse> calculate(@PathVariable @Min(1) Long id,
                                                            @Valid @RequestBody DerivedFactorCalculateRequest request) {
        return ApiResponse.ok(derivedFactorService.calculate(id, request));
    }

    @GetMapping("/{id}/results")
    public ApiResponse<PageResult<DerivedFactorResultResponse>> results(@PathVariable @Min(1) Long id,
                                                                        @Valid DerivedFactorResultQueryRequest request) {
        return ApiResponse.ok(derivedFactorService.listResults(id, request));
    }

    @GetMapping("/{id}/results/{fundId}")
    public ApiResponse<DerivedFactorResultResponse> fundResult(@PathVariable @Min(1) Long id,
                                                               @PathVariable @Min(1) Long fundId,
                                                               @Valid DerivedFactorResultQueryRequest request) {
        return ApiResponse.ok(derivedFactorService.getFundResult(id, fundId, request));
    }

    @GetMapping("/{id}/calculations")
    public ApiResponse<List<DerivedFactorCalculationResponse>> calculations(@PathVariable @Min(1) Long id) {
        return ApiResponse.ok(derivedFactorService.listCalculations(id));
    }
}
