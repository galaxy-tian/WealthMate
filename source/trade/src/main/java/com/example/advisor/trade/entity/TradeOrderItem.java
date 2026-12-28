package com.example.advisor.trade.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("trade_order_item")
public class TradeOrderItem {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long orderId;
    private Long fundId;
    private String direction;
    private BigDecimal amount;
    private BigDecimal shareAmount;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
