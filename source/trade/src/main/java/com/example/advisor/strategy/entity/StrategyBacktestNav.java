package com.example.advisor.strategy.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("strategy_backtest_nav")
public class StrategyBacktestNav {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long backtestId;
    private LocalDate navDate;
    private BigDecimal navValue;
    private BigDecimal cumulativeReturn;
    private BigDecimal benchmarkNav;
    private BigDecimal benchmarkReturn;
    private BigDecimal dailyReturn;
    private BigDecimal drawdown;
    private BigDecimal cashAmount;
    private BigDecimal totalAsset;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
