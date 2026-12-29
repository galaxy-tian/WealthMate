package com.example.advisor.trade.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("account_rebalance")
public class AccountRebalance {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String rebalanceNo;
    private Long accountId;
    private Long customerId;
    private Long productId;
    private Long strategyId;
    private Long tradeOrderId;
    private String rebalanceReason;
    private BigDecimal totalAsset;
    private BigDecimal availableAmount;
    private String beforeRiskLevel;
    private String afterRiskLevel;
    private BigDecimal maxDeviation;
    private BigDecimal estimatedBuyAmount;
    private BigDecimal estimatedSellAmount;
    private BigDecimal estimatedFee;
    private String creatorName;
    private String confirmerName;
    private String confirmOpinion;
    private Long approvedBy;
    private LocalDateTime approvedAt;
    private String rejectReason;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime confirmedAt;
    private LocalDateTime completedAt;
}
