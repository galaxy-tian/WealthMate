package com.example.advisor.trade.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("rebalance_comparison_snapshot")
public class RebalanceComparisonSnapshot {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long taskId;
    private Long fundId;
    private BigDecimal beforeWeight;
    private BigDecimal afterWeight;
    private BigDecimal targetWeight;
    private BigDecimal beforeMarketValue;
    private BigDecimal afterMarketValue;
    private LocalDateTime createTime;
}
