package com.example.advisor.client.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("client_report_trade_summary")
public class ClientReportTradeSummary {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long reportId;
    private String tradeType;
    private Integer tradeCount;
    private BigDecimal totalAmount;
    private BigDecimal confirmedAmount;
    private Integer failedCount;
    private LocalDateTime createTime;
}
