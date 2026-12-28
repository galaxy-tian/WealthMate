package com.example.advisor.trade.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("delivery_order")
public class DeliveryOrder {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String deliveryNo;
    private Long orderId;
    private Long orderItemId;
    private Long wealthAccountId;
    private Long fundId;
    private String direction;
    private BigDecimal confirmedAmount;
    private BigDecimal confirmedShare;
    private String result;
    private String errorCode;
    private String errorReason;
    private LocalDateTime confirmedAt;
    private LocalDateTime createdAt;
}
