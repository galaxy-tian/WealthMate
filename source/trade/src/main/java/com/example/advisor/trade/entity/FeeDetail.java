package com.example.advisor.trade.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("fee_detail")
public class FeeDetail {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String feeNo;
    private Long customerId;
    private Long accountId;
    private Long productId;
    private Long orderId;
    private Long tradeOrderId;
    private Long settlementId;
    private Long transactionFlowId;
    private Long deliveryOrderId;
    private String businessKey;
    private String sourceType;
    private Long sourceId;
    private Long reversalOfFeeId;
    private String idempotencyKey;
    private String feeType;
    private BigDecimal feeAmount;
    private LocalDate feeDate;
    private BigDecimal feeRate;
    private BigDecimal calculationBase;
    private String feeDescription;
    private LocalDate chargeDate;
    private String status;
    private String remark;
    private LocalDateTime createTime;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
