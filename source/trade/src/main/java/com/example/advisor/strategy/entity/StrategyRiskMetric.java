package com.example.advisor.strategy.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("strategy_risk_metric")
public class StrategyRiskMetric {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long strategyId;
    private LocalDate calculationDate;
    private BigDecimal annualReturn;
    private BigDecimal annualVolatility;
    private BigDecimal maxDrawdown;
    private BigDecimal sharpeRatio;
    private BigDecimal sortinoRatio;
    private BigDecimal calmarRatio;
    private LocalDateTime createTime;
}
