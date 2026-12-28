package com.example.advisor.factor.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("style_factor_item")
public class StyleFactorItem {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long styleFactorId;
    private Long baseFactorId;
    private Long derivedFactorId;
    private String sourceType;
    private String direction;
    private BigDecimal weight;
    private LocalDateTime createTime;
}
