package com.example.advisor.client.controller;

import com.example.advisor.client.dto.ClientDisclosureDetailResponse;
import com.example.advisor.client.dto.ClientDisclosureItemResponse;
import com.example.advisor.client.dto.ClientDisclosureQueryRequest;
import com.example.advisor.client.dto.ClientDisclosureStatsResponse;
import com.example.advisor.client.service.ClientDisclosureService;
import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.common.api.PageResult;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@Validated
@RestController
@RequiredArgsConstructor
public class ClientDisclosureController {

    private final ClientDisclosureService clientDisclosureService;

    @GetMapping("/api/client/disclosures")
    public ApiResponse<PageResult<ClientDisclosureItemResponse>> list(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @Valid ClientDisclosureQueryRequest request) {
        return ApiResponse.ok(clientDisclosureService.list(authorization, request));
    }

    @GetMapping("/api/client/disclosures/statistics")
    public ApiResponse<ClientDisclosureStatsResponse> stats(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        return ApiResponse.ok(clientDisclosureService.stats(authorization));
    }

    @GetMapping("/api/client/disclosures/unread-count")
    public ApiResponse<Map<String, Long>> unreadCount(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        return ApiResponse.ok(Map.of("count", clientDisclosureService.unreadCount(authorization)));
    }

    @GetMapping("/api/client/disclosures/{id}")
    public ApiResponse<ClientDisclosureDetailResponse> detail(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable @Min(value = 1, message = "id must be greater than 0") Long id) {
        return ApiResponse.ok(clientDisclosureService.detail(authorization, id));
    }

    @PostMapping("/api/client/disclosures/{id}/read")
    public ApiResponse<Void> markRead(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable @Min(value = 1, message = "id must be greater than 0") Long id) {
        clientDisclosureService.markRead(authorization, id);
        return ApiResponse.ok(null);
    }

    @PostMapping("/api/client/disclosures/mark-all-read")
    public ApiResponse<Void> markAllRead(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        clientDisclosureService.markAllRead(authorization);
        return ApiResponse.ok(null);
    }
}
