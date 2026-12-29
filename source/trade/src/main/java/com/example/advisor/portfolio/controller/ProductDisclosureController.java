package com.example.advisor.portfolio.controller;

import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.portfolio.dto.ProductDisclosureQueryRequest;
import com.example.advisor.portfolio.dto.ProductDisclosureRequest;
import com.example.advisor.portfolio.dto.ProductDisclosureResponse;
import com.example.advisor.portfolio.dto.ProductDisclosureStatusRequest;
import com.example.advisor.portfolio.service.ProductDisclosureService;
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

import java.util.Map;

@Validated
@RestController
@RequiredArgsConstructor
public class ProductDisclosureController {

    private final ProductDisclosureService productDisclosureService;

    @GetMapping("/api/portfolio-products/{productId}/disclosures")
    public ApiResponse<PageResult<ProductDisclosureResponse>> listDisclosures(
            @PathVariable @Min(value = 1, message = "productId must be greater than 0") Long productId,
            @Valid ProductDisclosureQueryRequest request) {
        return ApiResponse.ok(productDisclosureService.listDisclosures(productId, request));
    }

    @PostMapping("/api/portfolio-products/{productId}/disclosures")
    public ApiResponse<Map<String, Long>> createDisclosure(
            @PathVariable @Min(value = 1, message = "productId must be greater than 0") Long productId,
            @Valid @RequestBody ProductDisclosureRequest request) {
        return ApiResponse.ok(Map.of("disclosureId", productDisclosureService.createDisclosure(productId, request)));
    }

    @GetMapping("/api/product-disclosures/{id}")
    public ApiResponse<ProductDisclosureResponse> getDisclosure(
            @PathVariable @Min(value = 1, message = "id must be greater than 0") Long id) {
        return ApiResponse.ok(productDisclosureService.getDisclosure(id));
    }

    @PutMapping("/api/product-disclosures/{id}")
    public ApiResponse<Void> updateDisclosure(
            @PathVariable @Min(value = 1, message = "id must be greater than 0") Long id,
            @Valid @RequestBody ProductDisclosureRequest request) {
        productDisclosureService.updateDisclosure(id, request);
        return ApiResponse.ok(null);
    }

    @PutMapping("/api/portfolio-product-disclosures/{id}")
    public ApiResponse<Void> updateDisclosureAlias(
            @PathVariable @Min(value = 1, message = "id must be greater than 0") Long id,
            @Valid @RequestBody ProductDisclosureRequest request) {
        productDisclosureService.updateDisclosure(id, request);
        return ApiResponse.ok(null);
    }

    @PostMapping("/api/product-disclosures/{id}/status")
    public ApiResponse<Void> updateStatus(
            @PathVariable @Min(value = 1, message = "id must be greater than 0") Long id,
            @Valid @RequestBody ProductDisclosureStatusRequest request) {
        productDisclosureService.updateStatus(id, request);
        return ApiResponse.ok(null);
    }

    @PostMapping("/api/portfolio-product-disclosures/{id}/publish")
    public ApiResponse<Void> publishDisclosure(
            @PathVariable @Min(value = 1, message = "id must be greater than 0") Long id) {
        ProductDisclosureStatusRequest request = new ProductDisclosureStatusRequest();
        request.setStatus("PUBLISHED");
        productDisclosureService.updateStatus(id, request);
        return ApiResponse.ok(null);
    }

    @PostMapping("/api/portfolio-product-disclosures/{id}/archive")
    public ApiResponse<Void> archiveDisclosure(
            @PathVariable @Min(value = 1, message = "id must be greater than 0") Long id) {
        ProductDisclosureStatusRequest request = new ProductDisclosureStatusRequest();
        request.setStatus("ARCHIVED");
        productDisclosureService.updateStatus(id, request);
        return ApiResponse.ok(null);
    }
}
