package com.example.advisor.portfolio.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("product_risk_rule")
public class ProductRiskRule {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long productId;
    private String ruleCode;
    private String ruleName;
    private String ruleValue;
    private Integer enabled;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
