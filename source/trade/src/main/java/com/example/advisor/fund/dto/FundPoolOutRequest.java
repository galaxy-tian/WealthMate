package com.example.advisor.fund.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class FundPoolOutRequest {

    @NotNull(message = "fundId cannot be null")
    private Long fundId;

    private String outReason;
    private Long createdBy;
}
