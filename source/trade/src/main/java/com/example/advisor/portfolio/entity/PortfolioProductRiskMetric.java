package com.example.advisor.portfolio.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("portfolio_product_risk_metric")
public class PortfolioProductRiskMetric {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long productId;
    private LocalDate calculationDate;
    private BigDecimal annualReturn;
    private BigDecimal annualVolatility;
    private BigDecimal maxDrawdown;
    private BigDecimal sharpeRatio;
    private BigDecimal sortinoRatio;
    private BigDecimal calmarRatio;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
