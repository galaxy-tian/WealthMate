package com.example.advisor.fund.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("fund_industry_allocation")
public class FundIndustryAllocation {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long fundId;
    private LocalDate reportDate;
    private String industryName;
    private BigDecimal ratio;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
