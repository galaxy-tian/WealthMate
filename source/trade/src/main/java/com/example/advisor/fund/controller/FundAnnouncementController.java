package com.example.advisor.fund.controller;

import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.fund.dto.FundAnnouncementQueryRequest;
import com.example.advisor.fund.dto.FundAnnouncementResponse;
import com.example.advisor.fund.dto.FundAnnouncementSaveRequest;
import com.example.advisor.fund.dto.TextStatusUpdateRequest;
import com.example.advisor.fund.service.FundAnnouncementService;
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
@RequestMapping("/api/fund-announcements")
public class FundAnnouncementController {

    private final FundAnnouncementService fundAnnouncementService;

    @GetMapping
    public ApiResponse<PageResult<FundAnnouncementResponse>> searchAnnouncements(@Valid FundAnnouncementQueryRequest request) {
        return ApiResponse.ok(fundAnnouncementService.searchAnnouncements(request));
    }

    @GetMapping("/{id}")
    public ApiResponse<FundAnnouncementResponse> getAnnouncement(@PathVariable @Min(value = 1, message = "id must be greater than 0") Long id) {
        return ApiResponse.ok(fundAnnouncementService.getAnnouncement(id));
    }

    @PostMapping
    public ApiResponse<Long> createAnnouncement(@Valid @RequestBody FundAnnouncementSaveRequest request) {
        return ApiResponse.ok(fundAnnouncementService.createAnnouncement(request));
    }

    @PutMapping("/{id}")
    public ApiResponse<Void> updateAnnouncement(@PathVariable @Min(value = 1, message = "id must be greater than 0") Long id,
                                                @Valid @RequestBody FundAnnouncementSaveRequest request) {
        fundAnnouncementService.updateAnnouncement(id, request);
        return ApiResponse.ok(null);
    }

    @PostMapping("/{id}/status")
    public ApiResponse<Void> updateStatus(@PathVariable @Min(value = 1, message = "id must be greater than 0") Long id,
                                          @Valid @RequestBody TextStatusUpdateRequest request) {
        fundAnnouncementService.updateStatus(id, request.getStatus());
        return ApiResponse.ok(null);
    }
}
