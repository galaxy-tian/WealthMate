package com.example.advisor.factor.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class FactorImportLogResponse {

    private Long importLogId;
    private String batchNo;
    private String factorCode;
    private String fileName;
    private String sourceType;
    private String importStatus;
    private Integer totalCount;
    private Integer successCount;
    private Integer failCount;
    private String errorMessage;
    private String operatorName;
    private Long createdBy;
    private LocalDateTime finishTime;
    private LocalDateTime createdAt;
}
