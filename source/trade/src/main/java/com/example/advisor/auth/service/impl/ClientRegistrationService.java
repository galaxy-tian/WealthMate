package com.example.advisor.auth.service.impl;

import com.example.advisor.common.exception.BusinessException;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@ConditionalOnProperty(name = "advisor.unified", havingValue = "true")
public class ClientRegistrationService {
    private final JdbcTemplate db;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    public ClientRegistrationService(JdbcTemplate db) {
        this.db = db;
    }

    @Transactional
    public void register(String username, String password, String realName) {
        String passwordHash = encoder.encode(password);
        // The transaction pins one MySQL connection, including both LAST_INSERT_ID() reads.
        // Always create a new unassessed customer. Opening a wealth account is a separate flow.
        db.update("INSERT INTO customer (customer_no, customer_name) VALUES (?, ?)",
                "C" + UUID.randomUUID().toString().replace("-", ""), realName);
        Long customerId = db.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        try {
            db.update("INSERT INTO ua_user (username, password_hash, display_name, customer_id) VALUES (?, ?, ?, ?)",
                    username, passwordHash, realName, customerId);
        } catch (DuplicateKeyException duplicate) {
            // The unique constraint also covers concurrent requests. Roll back the new customer.
            throw new BusinessException(409, "用户名已存在，请更换用户名");
        }
        Long userId = db.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        int assigned = db.update("""
                INSERT INTO sys_user_role (user_id, role_id)
                SELECT ?, id FROM sys_role WHERE role_code = 'CLIENT' AND status = 1
                """, userId);
        if (assigned != 1) {
            throw new BusinessException(503, "投资者注册暂不可用，请联系管理员");
        }
    }
}
