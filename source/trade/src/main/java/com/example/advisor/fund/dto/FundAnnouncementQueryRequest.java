package com.example.advisor.fund.dto;

import jakarta.validation.constraints.Min;
import lombok.Data;

import java.time.LocalDate;

@Data
public class FundAnnouncementQueryRequest {

    private Long fundId;
    private String announcementType;
    private String keyword;
    private String status;
    private LocalDate startDate;
    private LocalDate endDate;

    @Min(value = 1, message = "pageNo must be greater than 0")
    private Integer pageNo = 1;

    @Min(value = 1, message = "pageSize must be greater than 0")
    private Integer pageSize = 10;
}
