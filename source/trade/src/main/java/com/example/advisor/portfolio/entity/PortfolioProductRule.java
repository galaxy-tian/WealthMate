package com.example.advisor.portfolio.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("portfolio_product_rule")
public class PortfolioProductRule {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long productId;
    private BigDecimal minBuyAmount;
    private BigDecimal minAppendAmount;
    private BigDecimal minAdditionalAmount;
    private BigDecimal minRedeemAmount;
    private BigDecimal minRedeemShare;
    private BigDecimal buyFeeRate;
    private BigDecimal redeemFeeRate;
    private BigDecimal advisoryFeeRate;
    private BigDecimal managementFeeRate;
    private String performanceFeeRule;
    private Integer settlementDays;
    private Integer buyConfirmDays;
    private Integer redeemConfirmDays;
    private Boolean allowPartialRedeem;
    private Boolean allowFullRedeem;
    private Integer lockPeriodDays;
    private String feeRule;
    private String redeemRule;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
