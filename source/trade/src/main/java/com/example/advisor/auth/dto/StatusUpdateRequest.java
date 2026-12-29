package com.example.advisor.auth.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class StatusUpdateRequest {

    @NotNull(message = "status cannot be null")
    private Integer status;
}
