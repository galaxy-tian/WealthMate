package com.example.advisor.strategy.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("strategy_rebalance_rule")
public class StrategyRebalanceRule {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long strategyId;
    private String ruleName;
    private String rebalanceMode;
    private BigDecimal thresholdValue;
    private String cycle;
    private BigDecimal deviationThreshold;
    private BigDecimal singleFundThreshold;
    private BigDecimal assetClassThreshold;
    private BigDecimal minTradeAmount;
    private BigDecimal minTradeRatio;
    private BigDecimal maxSingleFundWeight;
    private BigDecimal maxCompanyConcentration;
    private BigDecimal maxIndustryConcentration;
    private BigDecimal cashReserveRatio;
    private Boolean enabled;
    private LocalDateTime lastCheckTime;
    private LocalDateTime nextCheckTime;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
