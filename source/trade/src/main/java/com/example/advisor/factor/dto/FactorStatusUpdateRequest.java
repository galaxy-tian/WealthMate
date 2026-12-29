package com.example.advisor.factor.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class FactorStatusUpdateRequest {

    @NotBlank(message = "status cannot be blank")
    private String status;
}
