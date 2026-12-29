package com.example.advisor.trade.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("transaction_flow")
public class TransactionFlow {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long accountId;
    private Long customerId;
    private Long productId;
    private Long tradeOrderId;
    private Long deliveryOrderId;
    private String businessKey;
    private String sourceType;
    private Long sourceId;
    private Long reversalOfFlowId;
    private String idempotencyKey;
    private String flowNo;
    private String flowType;
    private BigDecimal amount;
    private BigDecimal beforeAmount;
    private BigDecimal afterAmount;
    private String status;
    private LocalDateTime flowTime;
    private String remark;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
