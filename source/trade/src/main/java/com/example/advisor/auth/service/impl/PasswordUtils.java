package com.example.advisor.auth.service.impl;

final class PasswordUtils {

    private PasswordUtils() {
    }

    static boolean matches(String rawPassword, String storedPassword) {
        if (rawPassword == null || storedPassword == null) {
            return false;
        }
        return new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder().matches(rawPassword, storedPassword);
    }
}
