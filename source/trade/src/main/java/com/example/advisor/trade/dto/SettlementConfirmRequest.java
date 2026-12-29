package com.example.advisor.trade.dto;

import lombok.Data;

import java.util.List;

@Data
public class SettlementConfirmRequest {

    private Long orderId;
    private java.time.LocalDate actualConfirmDate;
    private String result;
    private String errorCode;
    private String errorReason;
    @com.fasterxml.jackson.annotation.JsonSetter(nulls = com.fasterxml.jackson.annotation.Nulls.AS_EMPTY)
    private List<SettlementConfirmItemRequest> items;
}
