package com.example.advisor.fund.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("fund_holding")
public class FundHolding {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long fundId;
    private LocalDate reportDate;
    private String holdingName;
    private String holdingCode;
    private String holdingType;
    private BigDecimal marketValue;
    private BigDecimal ratio;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
