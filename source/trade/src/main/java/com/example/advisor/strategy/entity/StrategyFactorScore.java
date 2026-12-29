package com.example.advisor.strategy.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("strategy_factor_score")
public class StrategyFactorScore {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long strategyId;
    private Long fundId;
    private LocalDate scoreDate;
    private BigDecimal totalScore;
    private String detailJson;
    private LocalDateTime createdAt;
}
