package com.example.advisor.trade.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("error_trade_record")
public class ErrorTradeRecord {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String errorNo;
    private Long settlementId;
    private Long orderId;
    private Long orderDetailId;
    private Long productId;
    private Long accountId;
    private Long originalFundId;
    private String errorType;
    private String errorReason;
    private BigDecimal failedAmount;
    private BigDecimal failedShare;
    private String handleStatus;
    private String handleMethod;
    @com.baomidou.mybatisplus.annotation.TableField(updateStrategy = com.baomidou.mybatisplus.annotation.FieldStrategy.ALWAYS)
    private Long replacementFundId;
    private Long retryOrderId;
    private Long handlerId;
    private String handlerName;
    private String handleOpinion;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private LocalDateTime resolvedAt;
    private LocalDateTime closedAt;
}
