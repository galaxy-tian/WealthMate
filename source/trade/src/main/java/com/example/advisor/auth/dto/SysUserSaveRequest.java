package com.example.advisor.auth.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class SysUserSaveRequest {

    @NotBlank(message = "username cannot be blank")
    private String username;

    private String password;

    @NotBlank(message = "displayName cannot be blank")
    private String displayName;

    private String phone;
    private String email;
    private Integer status;
}
