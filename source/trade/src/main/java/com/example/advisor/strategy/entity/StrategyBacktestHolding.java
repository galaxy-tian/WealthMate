package com.example.advisor.strategy.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("strategy_backtest_holding")
public class StrategyBacktestHolding {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long backtestId;
    private LocalDate snapshotDate;
    private Long fundId;
    private String fundCode;
    private String fundName;
    private String fundType;
    private BigDecimal holdingUnits;
    private BigDecimal nav;
    private BigDecimal marketValue;
    private BigDecimal weight;
    private BigDecimal targetWeight;
    private BigDecimal deviation;
    private BigDecimal costAmount;
    private BigDecimal floatingProfit;
    private Integer sortNo;
    private LocalDateTime createdAt;
}
