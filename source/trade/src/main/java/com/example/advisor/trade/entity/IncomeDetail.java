package com.example.advisor.trade.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("income_detail")
public class IncomeDetail {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long accountId;
    private Long productId;
    private Long fundId;
    private LocalDate incomeDate;
    private String incomeType;
    private BigDecimal incomeAmount;
    private BigDecimal accumulatedIncome;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
