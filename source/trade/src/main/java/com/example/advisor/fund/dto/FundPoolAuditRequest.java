package com.example.advisor.fund.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class FundPoolAuditRequest {

    @NotBlank(message = "auditType cannot be blank")
    private String auditType;

    @NotBlank(message = "auditStatus cannot be blank")
    private String auditStatus;

    private Long auditorId;
    private String auditOpinion;
}
