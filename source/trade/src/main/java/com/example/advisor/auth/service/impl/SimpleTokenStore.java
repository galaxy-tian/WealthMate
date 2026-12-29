package com.example.advisor.auth.service.impl;

import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Component
class SimpleTokenStore {

    private record Session(long userId, long expiresAt) {}
    private final Map<String, Session> tokenUserMap = new ConcurrentHashMap<>();
    private static final long LIFETIME = Duration.ofHours(8).toMillis();

    String issue(Long userId) {
        String token = "SIMPLE-" + userId + "-" + UUID.randomUUID();
        long now = System.currentTimeMillis();
        tokenUserMap.values().removeIf(session -> session.expiresAt() <= now);
        tokenUserMap.put(token, new Session(userId, now + LIFETIME));
        return token;
    }

    Long resolve(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        String normalized = token.trim();
        if (normalized.regionMatches(true, 0, "Bearer ", 0, 7)) {
            normalized = normalized.substring(7).trim();
        }
        Session session = tokenUserMap.get(normalized);
        if (session == null) return null;
        if (session.expiresAt() <= System.currentTimeMillis()) {
            tokenUserMap.remove(normalized, session);
            return null;
        }
        return session.userId();
    }

    void revokeAll(long userId) {
        // Never end sessions on rollback. Invalidate every tab once the new identity is committed.
        if (TransactionSynchronizationManager.isSynchronizationActive()
                && TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override public void afterCommit() { removeUserSessions(userId); }
            });
        } else {
            removeUserSessions(userId);
        }
    }

    private void removeUserSessions(long userId) {
        tokenUserMap.values().removeIf(session -> session.userId() == userId);
    }

    void revoke(String token) {
        if (token == null || token.isBlank()) {
            return;
        }
        String normalized = token.trim();
        if (normalized.regionMatches(true, 0, "Bearer ", 0, 7)) {
            normalized = normalized.substring(7).trim();
        }
        tokenUserMap.remove(normalized);
    }
}
