package com.example.advisor.portfolio.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ProductApprovalDecisionRequest {

    @NotNull(message = "approvalId cannot be null")
    @Min(value = 1, message = "approvalId must be greater than 0")
    private Long approvalId;

    @NotBlank(message = "decision cannot be blank")
    @Size(max = 32, message = "decision length must be less than or equal to 32")
    private String decision;

    @Size(max = 500, message = "opinion length must be less than or equal to 500")
    private String opinion;
}
