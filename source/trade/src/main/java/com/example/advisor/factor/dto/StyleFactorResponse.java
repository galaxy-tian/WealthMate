package com.example.advisor.factor.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class StyleFactorResponse {

    private Long styleFactorId;
    private String styleCode;
    private String styleName;
    private String styleDesc;
    private Integer displayOrder;
    private Long factorId;
    private String factorCode;
    private String factorName;
    private BigDecimal weight;
    private BigDecimal thresholdValue;
    private Integer factorCount;
    private Integer fundCount;
    private java.util.List<StyleFactorItemResponse> items;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
