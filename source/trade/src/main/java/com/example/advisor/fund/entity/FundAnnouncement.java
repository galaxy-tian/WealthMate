package com.example.advisor.fund.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("fund_announcement")
public class FundAnnouncement {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long fundId;
    private String title;
    private String announcementType;
    private LocalDate publishDate;
    private String content;
    private String sourceUrl;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
