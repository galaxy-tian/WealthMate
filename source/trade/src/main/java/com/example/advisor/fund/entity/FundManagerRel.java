package com.example.advisor.fund.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("fund_manager_rel")
public class FundManagerRel {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long fundId;
    private Long managerId;
    private LocalDateTime startDate;
    private LocalDateTime endDate;
    private Integer currentFlag;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
