package com.example.advisor.auth.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class SysPermissionSaveRequest {

    @NotBlank(message = "permissionCode cannot be blank")
    private String permissionCode;

    @NotBlank(message = "permissionName cannot be blank")
    private String permissionName;

    @NotBlank(message = "permissionType cannot be blank")
    private String permissionType;

    private String path;
    private String requestMethod;
    private Integer status;
}
