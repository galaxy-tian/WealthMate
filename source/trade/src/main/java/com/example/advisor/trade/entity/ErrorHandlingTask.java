package com.example.advisor.trade.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("error_handling_task")
public class ErrorHandlingTask {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String errorTaskNo;
    private Long deliveryOrderId;
    private Long originalOrderId;
    private Long originalOrderItemId;
    private Long wealthAccountId;
    private Long originalFundId;
    @com.baomidou.mybatisplus.annotation.TableField(updateStrategy = com.baomidou.mybatisplus.annotation.FieldStrategy.ALWAYS)
    private Long replacementFundId;
    private String status;
    private String errorReason;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
