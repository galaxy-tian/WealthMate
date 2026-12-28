package com.example.advisor.portfolio.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;
import java.math.BigDecimal;

@Data
@TableName("portfolio_product")
public class PortfolioProduct {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String productCode;
    private String productName;
    private Long strategyId;
    private Integer strategyVersion;
    private String riskLevel;
    private BigDecimal targetReturn;
    private String investmentHorizon;
    private Integer minHoldingDays;
    private String suitableCustomer;
    private String productTags;
    private String productSummary;
    private String investPeriod;
    private String productType;
    private String description;
    private String status;
    private Integer version;
    private BigDecimal currentScale;
    private BigDecimal scaleLimit;
    private Long creatorId;
    private String creatorName;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime listedTime;
    private LocalDateTime terminatedTime;
}
