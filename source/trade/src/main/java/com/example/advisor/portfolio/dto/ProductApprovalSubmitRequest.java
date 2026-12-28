package com.example.advisor.portfolio.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ProductApprovalSubmitRequest {

    @NotNull(message = "productId cannot be null")
    @Min(value = 1, message = "productId must be greater than 0")
    private Long productId;

    @Size(max = 500, message = "opinion length must be less than or equal to 500")
    private String opinion;
}
