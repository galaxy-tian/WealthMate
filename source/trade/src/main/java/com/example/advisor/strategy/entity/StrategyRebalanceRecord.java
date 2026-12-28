package com.example.advisor.strategy.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("strategy_rebalance_record")
public class StrategyRebalanceRecord {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long strategyId;
    private String beforeSnapshot;
    private String afterSnapshot;
    private String reason;
    private String status;
    private Long createdBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
