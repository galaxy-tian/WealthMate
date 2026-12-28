package com.example.advisor.factor.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("derived_factor_item")
public class DerivedFactorItem {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long derivedFactorId;
    private Long factorId;
    private Long baseFactorId;
    private String factorDirection;
    private BigDecimal targetValue;
    private BigDecimal weight;
    private Integer sortNo;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
