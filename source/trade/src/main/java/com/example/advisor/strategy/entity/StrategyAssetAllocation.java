package com.example.advisor.strategy.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("strategy_asset_allocation")
public class StrategyAssetAllocation {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long strategyId;
    private String assetType;
    private BigDecimal targetRatio;
    private BigDecimal lowerLimit;
    private BigDecimal upperLimit;
    private Integer sortNo;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
