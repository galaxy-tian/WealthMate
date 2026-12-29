package com.example.advisor.client.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("client_report_risk_metric")
public class ClientReportRiskMetric {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long reportId;
    private BigDecimal annualVolatility;
    private BigDecimal maxDrawdown;
    private BigDecimal sharpeRatio;
    private BigDecimal concentration;
    private String riskLevel;
    private String riskChange;
    private LocalDateTime createTime;
}
