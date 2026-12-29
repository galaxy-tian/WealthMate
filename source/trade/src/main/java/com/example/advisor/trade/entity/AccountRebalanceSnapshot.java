package com.example.advisor.trade.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("account_rebalance_snapshot")
public class AccountRebalanceSnapshot {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long accountRebalanceId;
    private String snapshotType;
    private Long fundId;
    private BigDecimal weight;
    private BigDecimal marketValue;
    private BigDecimal share;
    private LocalDateTime createTime;
}
