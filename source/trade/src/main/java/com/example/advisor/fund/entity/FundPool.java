package com.example.advisor.fund.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("fund_pool")
public class FundPool {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long fundId;
    private String poolStatus;
    private String inReason;
    private String outReason;
    private Long createdBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
