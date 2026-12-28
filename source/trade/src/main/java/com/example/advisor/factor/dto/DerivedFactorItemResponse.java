package com.example.advisor.factor.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class DerivedFactorItemResponse {

    private Long itemId;
    private Long derivedFactorId;
    private Long factorId;
    private Long baseFactorId;
    private String factorCode;
    private String factorName;
    private String factorDirection;
    private BigDecimal targetValue;
    private BigDecimal weight;
    private Integer sortNo;
    private LocalDateTime createdAt;
}
