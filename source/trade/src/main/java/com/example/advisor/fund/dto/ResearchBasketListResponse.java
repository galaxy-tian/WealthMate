package com.example.advisor.fund.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ResearchBasketListResponse {

    private Long basketId;
    private String basketName;
    private String description;
    private Long fundCount;
    private LocalDateTime createdAt;
}
