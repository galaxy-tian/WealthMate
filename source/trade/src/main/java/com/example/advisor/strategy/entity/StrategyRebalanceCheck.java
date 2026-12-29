package com.example.advisor.strategy.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("strategy_rebalance_check")
public class StrategyRebalanceCheck {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long strategyId;
    private Long ruleId;
    private LocalDateTime checkTime;
    private String triggerStatus;
    private BigDecimal maxDeviation;
    private String triggerReason;
    private BigDecimal totalAsset;
    private BigDecimal currentCashRatio;
    private LocalDateTime createTime;
}
