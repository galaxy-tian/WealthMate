package com.example.advisor.trade.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import com.baomidou.mybatisplus.annotation.TableField;

import java.time.LocalDateTime;

@Data
@TableName("trade_reconciliation_issue")
public class TradeReconciliationIssue {

    @TableId(type = IdType.AUTO)
    private Long id;
    @TableField(exist = false)
    private String accountNo;
    @TableField(exist = false)
    private String orderNo;
    @TableField(exist = false)
    private String deliveryNo;
    private String issueCode;
    private String issueType;
    private String riskLevel;
    private String status;
    private String title;
    private String description;
    private Long wealthAccountId;
    private Long sourceTradeOrderId;
    private Long sourceDeliveryOrderId;
    private String sourceAuditNo;
    private String blockingReasons;
    private String evidenceLevel;
    private String detailJson;
    private LocalDateTime discoveredAt;
    private LocalDateTime lastReviewedAt;
    private String resolutionNote;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
