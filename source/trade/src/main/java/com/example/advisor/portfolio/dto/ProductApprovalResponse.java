package com.example.advisor.portfolio.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ProductApprovalResponse {

    private Long approvalId;
    private Long productId;
    private String productCode;
    private String productName;
    private Integer productVersion;
    private String auditNo;
    private String approvalType;
    private String status;
    private Long submitterId;
    private String submitterName;
    private Long approverId;
    private Long auditorId;
    private String auditorName;
    private String opinion;
    private String auditResult;
    private LocalDateTime submittedAt;
    private LocalDateTime approvedAt;
    private LocalDateTime createdAt;
}
