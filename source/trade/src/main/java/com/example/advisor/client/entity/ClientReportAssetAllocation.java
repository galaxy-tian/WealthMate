package com.example.advisor.client.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("client_report_asset_allocation")
public class ClientReportAssetAllocation {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long reportId;
    private LocalDate allocationDate;
    private String snapshotType;
    private String assetType;
    private BigDecimal assetRatio;
    private BigDecimal assetValue;
    private LocalDateTime createTime;
}
