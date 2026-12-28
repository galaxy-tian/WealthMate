package com.example.advisor.client.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("client_report_curve")
public class ClientReportCurve {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long reportId;
    private LocalDate curveDate;
    private BigDecimal assetValue;
    private BigDecimal cumulativeIncome;
    private BigDecimal benchmarkReturn;
    private BigDecimal periodIncome;
    private LocalDateTime createTime;
}
