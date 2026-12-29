package com.example.advisor.trade.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class DeliveryMockRequest {

    @NotNull(message = "orderId cannot be null")
    @Min(value = 1, message = "orderId must be greater than 0")
    private Long orderId;

    @NotBlank(message = "result cannot be blank")
    @Size(max = 32, message = "result length must be less than or equal to 32")
    private String result;

    @Size(max = 64, message = "errorCode length must be less than or equal to 64")
    private String errorCode;

    @Size(max = 500, message = "errorReason length must be less than or equal to 500")
    private String errorReason;

    @com.fasterxml.jackson.annotation.JsonSetter(nulls = com.fasterxml.jackson.annotation.Nulls.AS_EMPTY)
    private java.util.List<SettlementConfirmItemRequest> items;
}
