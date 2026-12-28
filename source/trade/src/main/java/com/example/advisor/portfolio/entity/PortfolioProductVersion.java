package com.example.advisor.portfolio.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("portfolio_product_version")
public class PortfolioProductVersion {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long productId;
    private Integer version;
    private String strategySnapshot;
    private String productSnapshot;
    private String fundSnapshot;
    private String ruleSnapshot;
    private String status;
    private String createdBy;
    private LocalDateTime createdAt;
}
