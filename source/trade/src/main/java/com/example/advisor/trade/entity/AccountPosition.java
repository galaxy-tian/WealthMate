package com.example.advisor.trade.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("account_position")
public class AccountPosition {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long wealthAccountId;
    private Long fundId;
    private BigDecimal shareAmount;
    private BigDecimal marketValue;
    private BigDecimal costAmount;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
