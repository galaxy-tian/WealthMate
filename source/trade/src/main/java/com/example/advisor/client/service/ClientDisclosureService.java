package com.example.advisor.client.service;

import com.example.advisor.client.dto.ClientDisclosureDetailResponse;
import com.example.advisor.client.dto.ClientDisclosureItemResponse;
import com.example.advisor.client.dto.ClientDisclosureQueryRequest;
import com.example.advisor.client.dto.ClientDisclosureStatsResponse;
import com.example.advisor.common.api.PageResult;

public interface ClientDisclosureService {
    java.util.List<com.example.advisor.portfolio.entity.PortfolioProductDisclosure> visibleForProduct(
            com.example.advisor.auth.dto.AuthenticatedClient client, Long productId);


    PageResult<ClientDisclosureItemResponse> list(String authorization, ClientDisclosureQueryRequest request);

    ClientDisclosureDetailResponse detail(String authorization, Long disclosureId);

    void markRead(String authorization, Long disclosureId);

    void markAllRead(String authorization);

    long unreadCount(String authorization);

    ClientDisclosureStatsResponse stats(String authorization);
}
