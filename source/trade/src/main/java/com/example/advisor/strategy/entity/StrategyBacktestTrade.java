package com.example.advisor.strategy.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("strategy_backtest_trade")
public class StrategyBacktestTrade {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long backtestId;
    private String tradeNo;
    private LocalDate tradeDate;
    private Long fundId;
    private String fundCode;
    private String fundName;
    private String tradeDirection;
    private String tradeReason;
    private BigDecimal tradeNav;
    private BigDecimal beforeWeight;
    private BigDecimal targetWeight;
    private BigDecimal afterWeight;
    private BigDecimal tradeAmount;
    private BigDecimal tradeUnits;
    private BigDecimal feeAmount;
    private BigDecimal slippageAmount;
    private BigDecimal turnoverRate;
    private LocalDateTime createdAt;
}
