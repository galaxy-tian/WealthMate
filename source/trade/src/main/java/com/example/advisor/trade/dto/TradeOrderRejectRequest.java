package com.example.advisor.trade.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class TradeOrderRejectRequest {

    @NotNull(message = "orderId cannot be null")
    @Min(value = 1, message = "orderId must be greater than 0")
    private Long orderId;

    @NotBlank(message = "rejectReason cannot be blank")
    @Size(max = 500, message = "rejectReason length must be less than or equal to 500")
    private String rejectReason;
}
