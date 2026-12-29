package com.example.advisor.fund.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("fund_nav")
public class FundNav {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long fundId;
    private LocalDateTime navDate;
    private BigDecimal nav;
    private BigDecimal accumulatedNav;
    private BigDecimal dailyGrowthRate;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
