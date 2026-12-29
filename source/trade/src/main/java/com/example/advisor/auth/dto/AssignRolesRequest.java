package com.example.advisor.auth.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

@Data
public class AssignRolesRequest {

    @NotNull(message = "roleIds cannot be null")
    private List<Long> roleIds;
}
