package com.example.advisor.strategy.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class StrategyWarningActionRequest {

    private Long handledBy;
    private String handlerName;

    @Size(max = 500, message = "handleOpinion length must be less than or equal to 500")
    private String handleOpinion;
}
