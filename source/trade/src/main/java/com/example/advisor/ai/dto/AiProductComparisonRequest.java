package com.example.advisor.ai.dto;

import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;

@Data
public class AiProductComparisonRequest {

    @NotEmpty(message = "请选择需要比较的产品")
    private List<Long> productIds;

    private String clientRequestId;
}
