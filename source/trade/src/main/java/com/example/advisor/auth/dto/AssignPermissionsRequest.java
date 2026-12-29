package com.example.advisor.auth.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

@Data
public class AssignPermissionsRequest {

    @NotNull(message = "permissionIds cannot be null")
    private List<Long> permissionIds;
}
