package com.example.advisor.strategy.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class StrategyRebalanceRecordCreateRequest {

    private String beforeSnapshot;
    private String afterSnapshot;

    @Size(max = 500, message = "reason length must be less than or equal to 500")
    private String reason;

    private String status;
    private Long createdBy;
}
