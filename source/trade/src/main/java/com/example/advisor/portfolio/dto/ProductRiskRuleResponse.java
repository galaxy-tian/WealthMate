package com.example.advisor.portfolio.dto;

import lombok.Data;

@Data
public class ProductRiskRuleResponse {

    private Long ruleId;
    private Long productId;
    private String ruleCode;
    private String ruleName;
    private String ruleValue;
    private Integer enabled;
}
