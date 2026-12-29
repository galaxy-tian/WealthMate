package com.example.advisor.fund.dto;

import jakarta.validation.constraints.Min;
import lombok.Data;

@Data
public class FundPoolAuditQueryRequest {

    private Long fundPoolId;
    private String auditType;
    private String auditStatus;

    @Min(value = 1, message = "pageNo must be greater than 0")
    private Integer pageNo = 1;

    @Min(value = 1, message = "pageSize must be greater than 0")
    private Integer pageSize = 10;
}
