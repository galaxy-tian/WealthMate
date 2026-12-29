package com.example.advisor.fund.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("research_basket_fund")
public class ResearchBasketFund {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long basketId;
    private Long fundId;
    private Integer sortNo;
    private LocalDateTime createdAt;
}
