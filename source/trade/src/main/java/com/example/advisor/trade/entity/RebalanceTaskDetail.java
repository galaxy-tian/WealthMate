package com.example.advisor.trade.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("rebalance_task_detail")
public class RebalanceTaskDetail {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long taskId;
    private Long fundId;
    private BigDecimal currentWeight;
    private BigDecimal targetWeight;
    private BigDecimal weightDeviation;
    private BigDecimal currentMarketValue;
    private BigDecimal targetMarketValue;
    private String adjustmentDirection;
    private BigDecimal adjustmentAmount;
    private BigDecimal estimatedShare;
    private String reason;
    private BigDecimal oldWeight;
    private BigDecimal newWeight;
    private BigDecimal diffWeight;
    private String tradeDirection;
    private BigDecimal estimateAmount;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime createTime;
}
