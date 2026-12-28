package com.example.advisor.trade.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("error_trade_handle_log")
public class ErrorTradeHandleLog {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long errorRecordId;
    private String operationType;
    private String beforeStatus;
    private String afterStatus;
    private Long originalFundId;
    private Long replacementFundId;
    private String operationContent;
    private String operatorName;
    private LocalDateTime createTime;
}
