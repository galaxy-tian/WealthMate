package com.example.advisor.strategy.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class StrategyMonitorRuleResponse {

    private Long ruleId;
    private Long strategyId;
    private String ruleName;
    private String monitorType;
    private String warningLevel;
    private BigDecimal thresholdValue;
    private String comparisonOperator;
    private Integer consecutiveDays;
    private Boolean enabled;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
