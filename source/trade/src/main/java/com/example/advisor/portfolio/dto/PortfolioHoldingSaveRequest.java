package com.example.advisor.portfolio.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

@Data
public class PortfolioHoldingSaveRequest {

    @NotNull(message = "productId cannot be null")
    @Min(value = 1, message = "productId must be greater than 0")
    private Long productId;

    @Valid
    @NotEmpty(message = "holdings cannot be empty")
    private List<PortfolioHoldingItemRequest> holdings;
}
