package com.example.advisor.strategy.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("strategy_holding")
public class StrategyHolding {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long strategyId;
    private Long fundId;
    private BigDecimal targetWeight;
    private BigDecimal lowerLimit;
    private BigDecimal upperLimit;
    private String roleType;
    private String selectionReason;
    private BigDecimal factorScore;
    private Integer sortNo;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
