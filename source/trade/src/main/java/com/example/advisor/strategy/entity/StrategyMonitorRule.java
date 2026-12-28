package com.example.advisor.strategy.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("strategy_monitor_rule")
public class StrategyMonitorRule {

    @TableId(type = IdType.AUTO)
    private Long id;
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
