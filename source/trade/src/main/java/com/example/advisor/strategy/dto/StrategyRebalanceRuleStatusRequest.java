package com.example.advisor.strategy.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class StrategyRebalanceRuleStatusRequest {

    @NotBlank(message = "status cannot be blank")
    private String status;
}
