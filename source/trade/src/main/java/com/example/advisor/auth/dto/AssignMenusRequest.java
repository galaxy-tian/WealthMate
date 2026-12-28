package com.example.advisor.auth.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

@Data
public class AssignMenusRequest {

    @NotNull(message = "menuIds cannot be null")
    private List<Long> menuIds;
}
