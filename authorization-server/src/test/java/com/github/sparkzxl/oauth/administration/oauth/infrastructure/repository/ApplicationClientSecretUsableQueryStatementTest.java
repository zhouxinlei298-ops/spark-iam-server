package com.github.sparkzxl.oauth.administration.oauth.infrastructure.repository;

import com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper.ApplicationClientSecretMapper;
import java.lang.reflect.Method;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;
import org.apache.ibatis.annotations.Select;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 可用密钥查询语句的边界语义：expires_at 与 issued_at + maxLifetime 必须同时满足，
 * issued_at 恰好等于 now - 180 天、expires_at 恰好等于 now 都视为到期（严格大于才可用）。
 * 语句取自 Mapper 注解，避免测到另一份 SQL。
 *
 * @author zhouxinlei
 * @since 2026-12-24
 */
class ApplicationClientSecretUsableQueryStatementTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 24, 17, 25, 0);
    private static final LocalDateTime NOT_BEFORE = NOW.minusDays(180);

    @Test
    void usableQueryHonoursStrictExpiresAtAndIssuedAtBoundaries() throws Exception {
        JdbcDataSource source = database();
        // 纳入：issued_at 只差 1 秒过线。
        insert(source, 2L, "app-a", "ACTIVE", null, NOT_BEFORE.plusSeconds(1));
        // 纳入：expires_at 比 now 晚 1 秒且签发时间在上限内。
        insert(source, 4L, "app-a", "ACTIVE", NOW.plusSeconds(1), NOW.minusDays(1));
        // 纳入：expires_at 很晚，但 issued_at 仍在 180 天内（min 取签发锚点）。
        insert(source, 6L, "app-a", "ACTIVE", NOW.plusDays(200), NOW.minusDays(1));
        // 纳入：RETIRING 且未到期、未过最长寿命（协议侧宽限期旧密钥仍可认证）。
        insert(source, 7L, "app-a", "RETIRING", NOW.plusHours(1), NOW.minusDays(1));
        // 纳入：expires_at 为 NULL 的存量行，按 issued_at 锚点封顶。
        insert(source, 9L, "app-a", "ACTIVE", null, NOW.minusDays(179));

        // 排除：issued_at 恰好等于 now - 180 天（严格大于才可用）。
        insert(source, 1L, "app-a", "ACTIVE", null, NOT_BEFORE);
        // 排除：expires_at 恰好等于 now。
        insert(source, 3L, "app-a", "ACTIVE", NOW, NOW.minusDays(1));
        // 排除：expires_at 更晚但 issued_at 已超出 180 天（改库延长也绕不过硬上限）。
        insert(source, 5L, "app-a", "ACTIVE", NOW.plusDays(200), NOW.minusDays(181));
        // 排除：REVOKED。
        insert(source, 8L, "app-a", "REVOKED", null, NOW.minusDays(1));
        // 排除：expires_at 早于 now。
        insert(source, 10L, "app-a", "ACTIVE", NOW.minusSeconds(1), NOW.minusDays(1));
        // 排除：其他应用。
        insert(source, 11L, "app-b", "ACTIVE", null, NOW.minusDays(1));

        assertThat(usableIds(source, "app-a", NOW, NOT_BEFORE)).containsExactlyInAnyOrder(2L, 4L, 6L, 7L, 9L);
    }

    private Set<Long> usableIds(JdbcDataSource source, String appId, LocalDateTime now, LocalDateTime notBefore)
            throws Exception {
        Method method = ApplicationClientSecretMapper.class.getMethod("listUsableByAppIdForProtocol",
                String.class, LocalDateTime.class, LocalDateTime.class);
        String sql = String.join(" ", method.getAnnotation(Select.class).value())
                .replace("#{appId}", "?").replace("#{now}", "?").replace("#{notBefore}", "?");
        assertThat(sql).contains("issued_at > ?");
        Set<Long> ids = new LinkedHashSet<>();
        try (Connection connection = source.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, appId);
            statement.setTimestamp(2, Timestamp.valueOf(now));
            statement.setTimestamp(3, Timestamp.valueOf(notBefore));
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    ids.add(rows.getLong(1));
                }
            }
        }
        return ids;
    }

    private JdbcDataSource database() throws SQLException {
        JdbcDataSource source = new JdbcDataSource();
        source.setURL("jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=MySQL;DB_CLOSE_DELAY=-1");
        try (Connection connection = source.getConnection()) {
            connection.createStatement().execute("CREATE TABLE sys_application_client_secret ("
                    + "id BIGINT PRIMARY KEY, tenant_id VARCHAR(100), app_id VARCHAR(100), "
                    + "secret_hash VARCHAR(100), secret_hint VARCHAR(10), status VARCHAR(20), "
                    + "expires_at TIMESTAMP, issued_at TIMESTAMP)");
        }
        return source;
    }

    private void insert(JdbcDataSource source, long id, String appId, String status,
                        LocalDateTime expiresAt, LocalDateTime issuedAt) throws SQLException {
        try (Connection connection = source.getConnection(); PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO sys_application_client_secret (id, tenant_id, app_id, secret_hash, status, expires_at, issued_at) "
                        + "VALUES (?, 'tenant-a', ?, 'hash', ?, ?, ?)")) {
            statement.setLong(1, id);
            statement.setString(2, appId);
            statement.setString(3, status);
            statement.setTimestamp(4, expiresAt == null ? null : Timestamp.valueOf(expiresAt));
            statement.setTimestamp(5, Timestamp.valueOf(issuedAt));
            statement.executeUpdate();
        }
    }
}
