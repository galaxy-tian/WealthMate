package com.example.advisor.client.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("client_investment_report")
public class ClientInvestmentReport {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String reportNo;
    private Long customerId;
    private Long accountId;
    private String reportType;
    private String reportPeriod;
    private LocalDate periodStart;
    private LocalDate periodEnd;
    private String reportTitle;
    private String status;
    private LocalDateTime publishTime;
    private LocalDateTime generatedAt;
    private Integer dataVersion;
    private String summary;
    private String riskNotice;
    private String failureStep;
    private String failureReason;
    private Integer retryable;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
