package com.example.advisor.auth.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
public class SysRoleResponse {

    private Long id;
    private String roleCode;
    private String roleName;
    private Integer status;
    private String remark;
    private List<Long> menuIds;
    private List<Long> permissionIds;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
