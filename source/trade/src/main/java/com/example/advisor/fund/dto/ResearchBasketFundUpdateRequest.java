package com.example.advisor.fund.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

@Data
public class ResearchBasketFundUpdateRequest {

    @NotEmpty(message = "fundIds cannot be empty")
    private List<@NotNull(message = "fundIds cannot contain null") Long> fundIds;
}
