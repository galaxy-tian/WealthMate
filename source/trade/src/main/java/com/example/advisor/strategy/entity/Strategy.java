package com.example.advisor.strategy.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;
import java.math.BigDecimal;

@Data
@TableName("strategy")
public class Strategy {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String strategyCode;
    private String strategyName;
    private String strategyType;
    private String riskLevel;
    private String investmentObjective;
    private String investmentHorizon;
    private BigDecimal targetReturn;
    private BigDecimal maxDrawdownLimit;
    private String applicableCustomer;
    private String description;
    private String status;
    private Integer version;
    private Long creatorId;
    private String creatorName;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
