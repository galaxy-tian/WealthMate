package com.example.advisor.trade.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("account_rebalance_detail")
public class AccountRebalanceDetail {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long accountRebalanceId;
    private Long fundId;
    private BigDecimal standardWeight;
    private BigDecimal currentWeight;
    private BigDecimal weightDeviation;
    private BigDecimal currentMarketValue;
    private BigDecimal targetMarketValue;
    private String adjustmentDirection;
    private BigDecimal adjustmentAmount;
    private BigDecimal estimatedShare;
    private String adjustmentReason;
    private LocalDateTime createTime;
}
