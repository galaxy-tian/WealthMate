package com.example.advisor.auth.dto;

import lombok.Builder;
import lombok.Data;

import java.util.List;

@Data
@Builder
public class LoginResponse {

    private String token;
    private Long userId;
    private String username;
    private String displayName;
    private List<String> roles;
    private List<String> permissions;
    private List<SysMenuResponse> menus;
}
