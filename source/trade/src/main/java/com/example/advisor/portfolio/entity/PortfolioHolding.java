package com.example.advisor.portfolio.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("portfolio_holding")
public class PortfolioHolding {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long productId;
    private Long fundId;
    private BigDecimal targetWeight;
    private BigDecimal minWeight;
    private BigDecimal maxWeight;
    private Integer sortNo;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
