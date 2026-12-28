package com.example.advisor.portfolio.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class PortfolioProductVersionResponse {

    private Long id;
    private Long productId;
    private Integer version;
    private String status;
    private String createdBy;
    private LocalDateTime createdAt;
}
