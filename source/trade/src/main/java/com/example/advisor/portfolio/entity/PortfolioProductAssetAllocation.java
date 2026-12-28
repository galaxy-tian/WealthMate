package com.example.advisor.portfolio.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("portfolio_product_asset_allocation")
public class PortfolioProductAssetAllocation {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long productId;
    private String assetType;
    private BigDecimal targetRatio;
    private BigDecimal lowerLimit;
    private BigDecimal upperLimit;
    private Integer sortNo;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
