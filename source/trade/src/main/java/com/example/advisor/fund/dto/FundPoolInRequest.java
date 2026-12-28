package com.example.advisor.fund.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class FundPoolInRequest {

    @NotNull(message = "fundId cannot be null")
    private Long fundId;

    private String inReason;
    private Long createdBy;
}
