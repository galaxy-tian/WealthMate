package com.example.advisor.auth.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
public class SysUserResponse {

    private Long id;
    private String username;
    private String displayName;
    private String phone;
    private String email;
    private Integer status;
    private List<Long> roleIds;
    private List<String> roles;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
