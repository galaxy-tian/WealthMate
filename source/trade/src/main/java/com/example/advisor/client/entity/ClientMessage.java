package com.example.advisor.client.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("client_message")
public class ClientMessage {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long customerId;
    private String messageKey;
    private String category;
    private String title;
    private String summary;
    private String content;
    private String priority;
    private String actionText;
    private String actionPath;
    private String relatedType;
    private Long relatedId;
    private String readStatus;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
