package com.example.advisor.trade.dto;

import lombok.Data;

@Data
public class RebalanceTaskActionRequest {

    private Long operatorId;
    private Integer revision;
    private String reason;
    private String opinion;
    private String approvalOpinion;
}
