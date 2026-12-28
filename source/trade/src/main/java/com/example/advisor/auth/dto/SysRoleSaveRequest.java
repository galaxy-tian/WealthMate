package com.example.advisor.auth.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class SysRoleSaveRequest {

    @NotBlank(message = "roleCode cannot be blank")
    private String roleCode;

    @NotBlank(message = "roleName cannot be blank")
    private String roleName;

    private Integer status;
    private String remark;
}
