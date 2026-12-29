package com.example.advisor.fund.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class FundPoolAuditResponse {

    private Long auditId;
    private Long fundPoolId;
    private String auditType;
    private String auditStatus;
    private Long auditorId;
    private String auditOpinion;
    private LocalDateTime auditTime;
    private LocalDateTime createdAt;
}
