package com.example.advisor.auth.dto;

import jakarta.validation.constraints.Min;
import lombok.Data;

@Data
public class SysPermissionQueryRequest {

    private String keyword;
    private String permissionType;
    private Integer status;

    @Min(value = 1, message = "pageNo must be greater than 0")
    private Integer pageNo = 1;

    @Min(value = 1, message = "pageSize must be greater than 0")
    private Integer pageSize = 10;
}
