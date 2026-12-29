package com.example.advisor.fund.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;

@Data
public class FundAnnouncementSaveRequest {

    @NotNull(message = "fundId cannot be null")
    private Long fundId;

    @NotBlank(message = "title cannot be blank")
    private String title;

    private String announcementType;

    @NotNull(message = "publishDate cannot be null")
    private LocalDate publishDate;

    private String content;
    private String sourceUrl;
    private String status;
}
