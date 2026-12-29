package com.example.advisor.trade.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("trade_order")
public class TradeOrder {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String orderNo;
    private Long taskId;
    private Long productId;
    private Long wealthAccountId;
    private Long accountRebalanceId;
    private Long originalOrderId;
    private Long originalDeliveryId;
    private Long errorRecordId;
    private Long originalFundId;
    private Long replacementFundId;
    private String businessKey;
    // Immutable client request snapshot; NULL on non-client and legacy orders.
    private java.math.BigDecimal clientAmount;
    private java.math.BigDecimal clientShares;
    private java.math.BigDecimal clientFeeRate;
    private java.math.BigDecimal clientFee;
    private java.math.BigDecimal referenceNav;
    private java.math.BigDecimal confirmedProductShares;
    private String orderType;
    private String sourceType;
    private String status;
    private String rejectReason;
    private LocalDateTime submittedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
