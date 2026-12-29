package com.example.advisor.strategy.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("strategy_performance")
public class StrategyPerformance {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long strategyId;
    private LocalDate performanceDate;
    private BigDecimal navValue;
    private BigDecimal dailyReturn;
    private BigDecimal cumulativeReturn;
    private BigDecimal benchmarkNav;
    private LocalDateTime createTime;
}
