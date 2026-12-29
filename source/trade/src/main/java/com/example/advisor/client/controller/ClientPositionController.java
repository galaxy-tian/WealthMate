package com.example.advisor.client.controller;

import com.example.advisor.client.dto.ClientPositionDetailResponse;
import com.example.advisor.client.dto.ClientPositionListResponse;
import com.example.advisor.client.service.ClientPositionService;
import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.common.api.PageResult;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequiredArgsConstructor
public class ClientPositionController {

    private final ClientPositionService clientPositionService;

    @GetMapping("/api/client/positions")
    public ApiResponse<PageResult<ClientPositionListResponse>> list(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestParam(required = false) Integer pageNo,
            @RequestParam(required = false) Integer pageSize,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) String positionType) {
        return ApiResponse.ok(clientPositionService.list(
                authorization,
                pageNo == null ? page : pageNo,
                pageSize == null ? size : pageSize,
                positionType));
    }

    @GetMapping("/api/client/positions/{id}")
    public ApiResponse<ClientPositionDetailResponse> detail(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable @Min(value = 1, message = "id must be greater than 0") Long id) {
        return ApiResponse.ok(clientPositionService.detail(authorization, id));
    }
}
