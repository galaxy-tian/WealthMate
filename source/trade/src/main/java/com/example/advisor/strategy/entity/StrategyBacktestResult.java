package com.example.advisor.strategy.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("strategy_backtest_result")
public class StrategyBacktestResult {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long backtestId;
    private BigDecimal cumulativeReturn;
    private BigDecimal annualReturn;
    private BigDecimal monthlyReturn;
    @TableField("return_3m")
    private BigDecimal return3m;
    @TableField("return_6m")
    private BigDecimal return6m;
    @TableField("return_1y")
    private BigDecimal return1y;
    private BigDecimal benchmarkReturn;
    private BigDecimal excessReturn;
    private BigDecimal annualVolatility;
    private BigDecimal downsideVolatility;
    private BigDecimal maxDrawdown;
    private LocalDate maxDrawdownStart;
    private LocalDate maxDrawdownEnd;
    @TableField("var_95")
    private BigDecimal var95;
    private BigDecimal sharpeRatio;
    private BigDecimal sortinoRatio;
    private BigDecimal calmarRatio;
    private BigDecimal informationRatio;
    private Integer rebalanceCount;
    private Integer tradeCount;
    private BigDecimal totalFee;
    private BigDecimal turnoverRate;
    private BigDecimal winRate;
    private BigDecimal positiveDayRatio;
    private Integer longestUpDays;
    private Integer longestDownDays;
    private Integer navCount;
    private String reportSummary;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
