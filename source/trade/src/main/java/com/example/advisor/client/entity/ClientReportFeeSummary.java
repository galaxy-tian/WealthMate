package com.example.advisor.client.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("client_report_fee_summary")
public class ClientReportFeeSummary {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long reportId;
    private String feeType;
    private BigDecimal feeAmount;
    private LocalDateTime createTime;
}
