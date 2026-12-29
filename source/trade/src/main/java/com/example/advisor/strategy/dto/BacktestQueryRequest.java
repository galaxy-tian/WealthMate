package com.example.advisor.strategy.dto;

import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

@Data
public class BacktestQueryRequest {

    private long pageNo = 1;
    private long pageSize = 10;
    private String keyword;
    private Long strategyId;
    private String status;
    private String creator;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate startDate;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate endDate;
}
