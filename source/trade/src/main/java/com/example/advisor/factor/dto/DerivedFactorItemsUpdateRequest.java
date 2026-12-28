package com.example.advisor.factor.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;

@Data
public class DerivedFactorItemsUpdateRequest {

    @Valid
    @NotEmpty(message = "items cannot be empty")
    private List<DerivedFactorItemSaveRequest> items;
}
