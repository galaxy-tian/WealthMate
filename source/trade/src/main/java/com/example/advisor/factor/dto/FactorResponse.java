package com.example.advisor.factor.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class FactorResponse {

    private Long factorId;
    private String factorCode;
    private String factorName;
    private String factorType;
    private String factorCategory;
    private String targetType;
    private String sourceType;
    private String dataSource;
    private String valueUnit;
    private String calculationFrequency;
    private String formula;
    private String description;
    private String applicableScope;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Integer treeNodeCount;
    private Integer latestValueCount;
}
