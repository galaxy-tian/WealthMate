package com.example.advisor.client.service;

import com.example.advisor.client.dto.ClientReportDetailResponse;
import com.example.advisor.client.dto.ClientReportItemResponse;
import com.example.advisor.client.dto.ClientReportQueryRequest;
import com.example.advisor.client.dto.ClientReportStatsResponse;
import com.example.advisor.client.dto.GenerateClientReportRequest;
import com.example.advisor.common.api.PageResult;

public interface ClientReportService {

    PageResult<ClientReportItemResponse> list(String authorization, ClientReportQueryRequest request);

    ClientReportDetailResponse detail(String authorization, Long reportId);

    ClientReportStatsResponse stats(String authorization);

    Long generate(GenerateClientReportRequest request);
}
