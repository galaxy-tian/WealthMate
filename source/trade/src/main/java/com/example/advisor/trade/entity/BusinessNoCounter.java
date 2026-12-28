package com.example.advisor.trade.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("business_no_counter")
public class BusinessNoCounter {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String counterKey;
    private String prefix;
    private LocalDate bizDate;
    private Long currentValue;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
