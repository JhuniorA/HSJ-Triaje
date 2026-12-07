package com.hospital.sanjose.repository;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class PasswordResetTokenRepository {
    private final JdbcTemplate jdbc;

    public PasswordResetTokenRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<LocalDateTime> findCreatedAt(Integer userId) {
        return jdbc.query(
                "SELECT created_at FROM password_reset_token WHERE user_id = ?",
                resultSet -> resultSet.next()
                        ? Optional.ofNullable(resultSet.getTimestamp("created_at"))
                                .map(Timestamp::toLocalDateTime)
                        : Optional.empty(),
                userId);
    }

    public void saveOrReplace(
            Integer userId, String tokenHash, LocalDateTime expiresAt, LocalDateTime createdAt) {
        jdbc.update("""
                INSERT INTO password_reset_token (user_id, token_hash, expires_at, created_at)
                VALUES (?, ?, ?, ?)
                ON DUPLICATE KEY UPDATE
                    token_hash = VALUES(token_hash),
                    expires_at = VALUES(expires_at),
                    created_at = VALUES(created_at)
                """, userId, tokenHash, expiresAt, createdAt);
    }

    public boolean hasValidToken(
            Integer userId, String tokenHash, LocalDateTime now) {
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*)
                FROM password_reset_token
                WHERE user_id = ? AND token_hash = ? AND expires_at > ?
                """, Integer.class, userId, tokenHash, now);
        return count != null && count > 0;
    }

    public void deleteByUserId(Integer userId) {
        jdbc.update("DELETE FROM password_reset_token WHERE user_id = ?", userId);
    }
}
