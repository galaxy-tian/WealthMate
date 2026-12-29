package com.example.advisor.fund.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("fund")
public class Fund {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String fundCode;
    private String fundName;
    private String fundType;
    private Integer riskLevel;
    private Long companyId;
    private LocalDateTime inceptionDate;
    private String currencyType;
    private BigDecimal latestNav;
    private Integer status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
