package com.example.advisor.fund.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("fund_tag")
public class FundTag {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String tagCode;
    private String tagName;
    private String tagType;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
