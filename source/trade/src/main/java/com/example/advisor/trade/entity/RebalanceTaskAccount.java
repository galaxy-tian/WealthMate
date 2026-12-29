package com.example.advisor.trade.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("rebalance_task_account")
public class RebalanceTaskAccount {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long taskId;
    private Long wealthAccountId;
    private String status;
    private LocalDateTime createdAt;
}
