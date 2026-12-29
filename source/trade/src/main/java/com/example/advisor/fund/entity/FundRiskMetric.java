package com.example.advisor.fund.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("fund_risk_metric")
public class FundRiskMetric {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long fundId;
    private LocalDate metricDate;
    private BigDecimal volatility;
    private BigDecimal maxDrawdown;
    private BigDecimal sharpeRatio;
    private BigDecimal standardDeviation;
    private BigDecimal downsideDeviation;
    private BigDecimal beta;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
