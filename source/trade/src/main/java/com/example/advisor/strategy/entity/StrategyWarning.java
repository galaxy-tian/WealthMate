package com.example.advisor.strategy.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("strategy_warning")
public class StrategyWarning {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String warningNo;
    private Long strategyId;
    private Long monitorRuleId;
    private String warningType;
    private String warningLevel;
    private String warningTitle;
    private String warningContent;
    private String warningMessage;
    private BigDecimal metricValue;
    private BigDecimal thresholdValue;
    private String warningStatus;
    private String status;
    private LocalDateTime triggerTime;
    private LocalDateTime warningTime;
    private LocalDateTime handledAt;
    private Long handledBy;
    private String handlerName;
    private String handleOpinion;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
