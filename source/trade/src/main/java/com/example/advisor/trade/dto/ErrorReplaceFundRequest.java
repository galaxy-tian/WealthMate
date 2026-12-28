package com.example.advisor.trade.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class ErrorReplaceFundRequest {

    @NotNull(message = "errorTaskId cannot be null")
    @Min(value = 1, message = "errorTaskId must be greater than 0")
    private Long errorTaskId;

    @NotNull(message = "replacementFundId cannot be null")
    @Min(value = 1, message = "replacementFundId must be greater than 0")
    private Long replacementFundId;
}
