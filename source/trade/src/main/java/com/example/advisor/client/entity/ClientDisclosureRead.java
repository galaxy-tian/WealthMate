package com.example.advisor.client.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("client_disclosure_read")
public class ClientDisclosureRead {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long disclosureId;
    private Long customerId;
    private String readStatus;
    private LocalDateTime firstReadTime;
    private LocalDateTime lastReadTime;
    private Integer readCount;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
