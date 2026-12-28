package com.example.advisor.auth.dto;

import jakarta.validation.constraints.Min;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class OperationLogQueryRequest {

    private Long userId;
    private String module;
    private String operation;
    private String result;
    private LocalDateTime startTime;
    private LocalDateTime endTime;

    @Min(value = 1, message = "pageNo must be greater than 0")
    private Integer pageNo = 1;

    @Min(value = 1, message = "pageSize must be greater than 0")
    private Integer pageSize = 10;
}
