package com.example.advisor.factor.dto;

import jakarta.validation.constraints.Min;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class FactorTreeFactorMountRequest {

    @Min(value = 1, message = "factorId must be greater than 0")
    private Long factorId;

    private List<@Min(value = 1, message = "factorId must be greater than 0") Long> factorIds = new ArrayList<>();
}
