package com.example.advisor.trade.dto;

import lombok.Data;

@Data
public class AccountRebalanceActionRequest {

    private Long operatorId;
    private String operatorName;
    private String reason;
    private String opinion;
}
