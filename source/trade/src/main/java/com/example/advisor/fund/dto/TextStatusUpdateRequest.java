package com.example.advisor.fund.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class TextStatusUpdateRequest {

    @NotBlank(message = "status cannot be blank")
    private String status;
}
