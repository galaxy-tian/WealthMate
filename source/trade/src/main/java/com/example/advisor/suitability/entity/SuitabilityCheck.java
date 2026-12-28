package com.example.advisor.suitability.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("suitability_check")
public class SuitabilityCheck {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long customerId;
    private Long productId;
    private String customerRiskLevel;
    private String productRiskLevel;
    private String checkResult;
    private String mismatchReason;
    private Integer confirmRequired;
    private Integer customerConfirmed;
    private LocalDateTime checkedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
