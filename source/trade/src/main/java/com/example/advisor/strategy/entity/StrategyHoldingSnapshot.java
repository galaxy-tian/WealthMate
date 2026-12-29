package com.example.advisor.strategy.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("strategy_holding_snapshot")
public class StrategyHoldingSnapshot {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long strategyId;
    private LocalDate snapshotDate;
    private BigDecimal totalAsset;
    private BigDecimal cashAmount;
    private Long fundId;
    private BigDecimal fundNav;
    private BigDecimal fundShare;
    private BigDecimal marketValue;
    private BigDecimal actualWeight;
    private BigDecimal targetWeight;
    private LocalDateTime createTime;
}
