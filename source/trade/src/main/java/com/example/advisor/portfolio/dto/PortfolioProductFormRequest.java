package com.example.advisor.portfolio.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;

/** One form submission, including optional review, commits or rolls back together. */
public record PortfolioProductFormRequest(
        @Positive Long productId,
        @Valid @NotNull PortfolioProductCreateRequest product,
        @NotEmpty List<@Valid @NotNull PortfolioHoldingItemRequest> holdings,
        @NotNull Boolean submit,
        @Size(max = 500) String opinion) {}
