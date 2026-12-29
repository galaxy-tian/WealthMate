package com.example.advisor.factor.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("factor_value")
public class FactorValue {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long factorId;
    private String targetType;
    private Long targetId;
    private LocalDate valueDate;
    private BigDecimal factorValue;
    private String sourceBatch;
    private LocalDateTime createdAt;
}
