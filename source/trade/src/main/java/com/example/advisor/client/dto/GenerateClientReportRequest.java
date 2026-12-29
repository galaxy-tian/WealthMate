package com.example.advisor.client.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;

@Data
public class GenerateClientReportRequest {

    @NotNull(message = "customerId cannot be null")
    private Long customerId;

    @NotNull(message = "accountId cannot be null")
    private Long accountId;

    @NotBlank(message = "reportType cannot be blank")
    private String reportType;

    @NotNull(message = "periodStart cannot be null")
    private LocalDate periodStart;

    @NotNull(message = "periodEnd cannot be null")
    private LocalDate periodEnd;

    @com.fasterxml.jackson.annotation.JsonIgnore
    private Long requesterUserId;
    private Long reviseReportId;

    private Boolean publishAfterGenerate = Boolean.TRUE;
}
