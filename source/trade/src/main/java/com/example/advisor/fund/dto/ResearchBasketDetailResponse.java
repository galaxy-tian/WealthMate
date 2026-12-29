package com.example.advisor.fund.dto;

import lombok.Data;

import java.util.List;

@Data
public class ResearchBasketDetailResponse {

    private Long basketId;
    private String basketName;
    private String description;
    private List<FundListResponse> funds;
}
