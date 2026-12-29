package com.example.advisor.factor.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("derived_factor_result_detail")
public class DerivedFactorResultDetail {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long resultId;
    private Long baseFactorId;
    private BigDecimal rawValue;
    private BigDecimal processedValue;
    private BigDecimal standardizedValue;
    private BigDecimal weightedScore;
    private LocalDateTime createTime;
}
