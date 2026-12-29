package com.example.advisor.factor.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("style_factor")
public class StyleFactor {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String styleCode;
    private String styleName;
    private String styleDesc;
    private Integer displayOrder;
    private Long factorId;
    private BigDecimal weight;
    private BigDecimal thresholdValue;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
