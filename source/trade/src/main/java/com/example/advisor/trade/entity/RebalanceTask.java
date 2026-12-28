package com.example.advisor.trade.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("rebalance_task")
public class RebalanceTask {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String taskNo;
    private String taskName;
    private Long productId;
    private Long strategyId;
    private Long ruleId;
    private String sourceType;
    private String taskStatus;
    private String triggerReason;
    private BigDecimal totalAsset;
    private BigDecimal estimatedBuyAmount;
    private BigDecimal estimatedSellAmount;
    private BigDecimal estimatedFee;
    private String operatorName;
    private LocalDateTime confirmTime;
    private LocalDateTime completeTime;
    private String status;
    private Long createdBy;
    private Long approvedBy;
    private LocalDateTime approvedAt;
    private String rejectReason;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
