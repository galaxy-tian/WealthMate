package com.example.advisor.client.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("client_report_asset_summary")
public class ClientReportAssetSummary {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long reportId;
    private BigDecimal openingAsset;
    private BigDecimal closingAsset;
    private BigDecimal availableAmount;
    private BigDecimal investedAmount;
    private BigDecimal periodIncome;
    private BigDecimal cumulativeIncome;
    private BigDecimal periodReturn;
    private BigDecimal cumulativeReturn;
    private BigDecimal benchmarkReturn;
    private BigDecimal netCashFlow;
    private LocalDateTime createTime;
}
