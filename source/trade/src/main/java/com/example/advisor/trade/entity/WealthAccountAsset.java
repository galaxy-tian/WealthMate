package com.example.advisor.trade.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("wealth_account_asset")
public class WealthAccountAsset {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long accountId;
    private LocalDate assetDate;
    private BigDecimal totalAsset;
    private BigDecimal availableAmount;
    private BigDecimal frozenAmount;
    private BigDecimal marketValue;
    private BigDecimal accumulatedIncome;
    private BigDecimal dailyIncome;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
