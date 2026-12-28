package com.example.advisor.fund.dto;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class FundAnnouncementResponse {

    private Long announcementId;
    private Long fundId;
    private String fundCode;
    private String fundName;
    private String title;
    private String announcementType;
    private LocalDate publishDate;
    private String content;
    private String sourceUrl;
    private String status;
    private LocalDateTime createdAt;
}
