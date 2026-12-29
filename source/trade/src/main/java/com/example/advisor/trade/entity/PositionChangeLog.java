package com.example.advisor.trade.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("position_change_log")
public class PositionChangeLog {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long wealthAccountId;
    private Long fundId;
    private Long tradeOrderId;
    private Long deliveryOrderId;
    private String businessKey;
    private String sourceType;
    private Long sourceId;
    private String changeType;
    private BigDecimal beforeQuantity;
    private BigDecimal changeQuantity;
    private BigDecimal afterQuantity;
    private BigDecimal unitNav;
    private BigDecimal changeAmount;
    private BigDecimal beforeCostAmount;
    private BigDecimal costChangeAmount;
    private BigDecimal afterCostAmount;
    private Boolean isReversal;
    private Long reversalOfLogId;
    private String remark;
    private LocalDateTime createdAt;
    private String createdBy;
}
