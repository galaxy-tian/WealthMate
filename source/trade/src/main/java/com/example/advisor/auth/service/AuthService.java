package com.example.advisor.auth.service;

import com.example.advisor.auth.dto.LoginRequest;
import com.example.advisor.auth.dto.LoginResponse;
import com.example.advisor.auth.dto.UserInfoResponse;

public interface AuthService {

    LoginResponse login(LoginRequest request);

    void logout(String token);

    UserInfoResponse getUserInfo(String token, Long userId);
}
