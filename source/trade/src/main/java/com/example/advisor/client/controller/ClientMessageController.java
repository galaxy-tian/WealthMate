package com.example.advisor.client.controller;

import com.example.advisor.client.dto.ClientMessageResponse;
import com.example.advisor.client.dto.ClientMessageStatsResponse;
import com.example.advisor.client.service.ClientMessageService;
import com.example.advisor.common.api.ApiResponse;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Validated
@RestController
@RequiredArgsConstructor
public class ClientMessageController {

    private final ClientMessageService clientMessageService;

    @GetMapping("/api/client/messages")
    public ApiResponse<List<ClientMessageResponse>> list(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        return ApiResponse.ok(clientMessageService.list(authorization));
    }

    @GetMapping("/api/client/messages/statistics")
    public ApiResponse<ClientMessageStatsResponse> stats(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        return ApiResponse.ok(clientMessageService.stats(authorization));
    }

    @GetMapping("/api/client/messages/{id}")
    public ApiResponse<ClientMessageResponse> detail(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable @Min(value = 1, message = "id must be greater than 0") Long id) {
        return ApiResponse.ok(clientMessageService.detail(authorization, id));
    }

    @PostMapping("/api/client/messages/{id}/read")
    public ApiResponse<Void> markRead(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable @Min(value = 1, message = "id must be greater than 0") Long id) {
        clientMessageService.markRead(authorization, id);
        return ApiResponse.ok(null);
    }

    @PostMapping("/api/client/messages/mark-all-read")
    public ApiResponse<Void> markAllRead(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        clientMessageService.markAllRead(authorization);
        return ApiResponse.ok(null);
    }
}
