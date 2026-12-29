package com.example.advisor.customer.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("customer_risk_assessment")
public class CustomerRiskAssessment {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long customerId;
    private String batchNo;
    private BigDecimal totalScore;
    private String riskLevel;
    private LocalDateTime assessTime;
    private LocalDateTime expireTime;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    @TableField(exist = false)
    private String questionnaireCode;

    @TableField(exist = false)
    private Integer questionnaireVersion;
}
