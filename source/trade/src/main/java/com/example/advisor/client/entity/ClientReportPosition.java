package com.example.advisor.client.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("client_report_position")
public class ClientReportPosition {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long reportId;
    private Long productId;
    private String productNameSnapshot;
    private BigDecimal openingMarketValue;
    private BigDecimal closingMarketValue;
    private BigDecimal holdingRatio;
    private BigDecimal periodIncome;
    private BigDecimal incomeContribution;
    private BigDecimal buyAmount;
    private BigDecimal redeemAmount;
    private LocalDateTime createTime;
}
