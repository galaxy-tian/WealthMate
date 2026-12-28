package com.example.advisor.factor.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("derived_factor_result")
public class DerivedFactorResult {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long derivedFactorId;
    private Long fundId;
    private LocalDate calculationDate;
    private BigDecimal rawScore;
    private BigDecimal normalizedScore;
    private BigDecimal percentileRank;
    private Integer ranking;
    private Integer sampleCount;
    private LocalDateTime createTime;
}
