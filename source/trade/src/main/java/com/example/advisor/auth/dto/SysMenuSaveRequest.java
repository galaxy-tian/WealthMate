package com.example.advisor.auth.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class SysMenuSaveRequest {

    private Long parentId;

    @NotBlank(message = "menuName cannot be blank")
    private String menuName;

    @NotBlank(message = "menuCode cannot be blank")
    private String menuCode;

    private String path;
    private String component;
    private String icon;
    private Integer sortNo;
    private Integer status;
}
