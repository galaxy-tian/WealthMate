package com.example.advisor.strategy.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("strategy_backtest")
public class StrategyBacktest {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String backtestNo;
    private String backtestName;
    private Long strategyId;
    private Integer strategyVersion;
    private LocalDate startDate;
    private LocalDate endDate;
    private BigDecimal initialAmount;
    private String benchmarkType;
    private String benchmarkName;
    private String rebalanceCycle;
    private Integer enableRebalance;
    private BigDecimal buyFeeRate;
    private BigDecimal sellFeeRate;
    private BigDecimal managementFeeRate;
    private BigDecimal slippageRate;
    private BigDecimal riskFreeRate;
    private String missingNavMethod;
    private Integer minFundCount;
    private String initialBuildDay;
    private BigDecimal annualReturn;
    private BigDecimal maxDrawdown;
    private BigDecimal volatility;
    private BigDecimal sharpeRatio;
    private String description;
    private String status;
    private Integer progress;
    private String currentStep;
    private String errorMessage;
    private Long creatorId;
    private String creatorName;
    private LocalDateTime createdAt;
    private LocalDateTime startedAt;
    private LocalDateTime finishedAt;
    private LocalDateTime updatedAt;
}
