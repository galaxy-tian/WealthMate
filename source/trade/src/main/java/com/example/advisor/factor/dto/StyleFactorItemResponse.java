package com.example.advisor.factor.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class StyleFactorItemResponse {

    private Long itemId;
    private Long baseFactorId;
    private Long derivedFactorId;
    private String sourceType;
    private String sourceCode;
    private String sourceName;
    private String direction;
    private BigDecimal weight;
}
