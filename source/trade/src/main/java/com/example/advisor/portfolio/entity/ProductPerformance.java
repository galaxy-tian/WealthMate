package com.example.advisor.portfolio.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("product_performance")
public class ProductPerformance {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long productId;
    private LocalDate performanceDate;
    private BigDecimal nav;
    private BigDecimal dailyReturn;
    private BigDecimal cumulativeReturn;
    private LocalDateTime createdAt;
}
