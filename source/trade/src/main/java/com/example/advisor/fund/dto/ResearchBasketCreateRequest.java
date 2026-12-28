package com.example.advisor.fund.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

@Data
public class ResearchBasketCreateRequest {

    @NotBlank(message = "basketName cannot be blank")
    @Size(max = 128, message = "basketName length must be less than or equal to 128")
    private String basketName;

    @Size(max = 500, message = "description length must be less than or equal to 500")
    private String description;

    @NotEmpty(message = "fundIds cannot be empty")
    private List<@NotNull(message = "fundIds cannot contain null") Long> fundIds;
}
