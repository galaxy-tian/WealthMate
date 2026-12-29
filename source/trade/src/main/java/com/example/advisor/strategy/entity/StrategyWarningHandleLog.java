package com.example.advisor.strategy.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("strategy_warning_handle_log")
public class StrategyWarningHandleLog {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long warningId;
    private String beforeStatus;
    private String afterStatus;
    private String operation;
    private String opinion;
    private String operatorName;
    private LocalDateTime createTime;
}
