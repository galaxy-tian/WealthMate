package com.example.advisor.fund.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("fund_return")
public class FundReturn {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long fundId;
    private LocalDate returnDate;
    @TableField("return_1w")
    private BigDecimal return1w;
    @TableField("return_1m")
    private BigDecimal return1m;
    @TableField("return_3m")
    private BigDecimal return3m;
    @TableField("return_6m")
    private BigDecimal return6m;
    @TableField("return_1y")
    private BigDecimal return1y;
    @TableField("return_3y")
    private BigDecimal return3y;
    private BigDecimal returnSinceInception;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
