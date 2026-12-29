package com.example.advisor.factor.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("derived_factor_calculation")
public class DerivedFactorCalculation {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long derivedFactorId;
    private LocalDate calculationDate;
    private String calculationStatus;
    private Integer totalFundCount;
    private Integer successCount;
    private Integer failureCount;
    private String errorMessage;
    private LocalDateTime startedAt;
    private LocalDateTime finishedAt;
    private String operatorName;
}
