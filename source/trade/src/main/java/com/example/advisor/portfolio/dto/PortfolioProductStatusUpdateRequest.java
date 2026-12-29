package com.example.advisor.portfolio.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class PortfolioProductStatusUpdateRequest {

    @NotBlank(message = "status cannot be blank")
    private String status;
}
