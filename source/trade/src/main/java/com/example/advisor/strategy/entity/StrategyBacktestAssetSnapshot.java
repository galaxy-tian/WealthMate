package com.example.advisor.strategy.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("strategy_backtest_asset_snapshot")
public class StrategyBacktestAssetSnapshot {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long backtestId;
    private LocalDate snapshotDate;
    private String assetType;
    private String assetName;
    private BigDecimal targetRatio;
    private BigDecimal actualRatio;
    private BigDecimal deviation;
    private BigDecimal marketValue;
    private Integer sortNo;
    private LocalDateTime createdAt;
}
