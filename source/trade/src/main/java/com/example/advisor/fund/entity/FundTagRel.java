package com.example.advisor.fund.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("fund_tag_rel")
public class FundTagRel {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long fundId;
    private Long tagId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
