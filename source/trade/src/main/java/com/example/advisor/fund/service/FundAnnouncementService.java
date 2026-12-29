package com.example.advisor.fund.service;

import com.example.advisor.common.api.PageResult;
import com.example.advisor.fund.dto.FundAnnouncementQueryRequest;
import com.example.advisor.fund.dto.FundAnnouncementResponse;
import com.example.advisor.fund.dto.FundAnnouncementSaveRequest;

public interface FundAnnouncementService {

    PageResult<FundAnnouncementResponse> searchAnnouncements(FundAnnouncementQueryRequest request);

    FundAnnouncementResponse getAnnouncement(Long id);

    Long createAnnouncement(FundAnnouncementSaveRequest request);

    void updateAnnouncement(Long id, FundAnnouncementSaveRequest request);

    void updateStatus(Long id, String status);
}
