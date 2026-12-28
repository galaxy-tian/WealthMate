package com.example.advisor.fund.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ManagerTimelineItemResponse {

    private Long managerId;
    private String managerName;
    private LocalDateTime startDate;
    private LocalDateTime endDate;
    private Integer currentFlag;
}
