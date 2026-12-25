package com.github.sparkzxl.oauth.administration.oauth.infrastructure.repository;

import com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper.ApplicationClientSecretMapper;
import java.lang.reflect.Method;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.apache.ibatis.annotations.Update;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 轮换宽限语句的 max(原到期, 宽限截止) 语义（051 M3 / 0014 P1）：原到期早于宽限截止被补到截止、
 * 原到期更晚则保留原值、原到期为 NULL 的存量行必填宽限截止；只改 ACTIVE 行——
 * 已 RETIRING 的行不回溯（后续配置改动不影响它们的到期时间），REVOKED 行不动。
 *
 * <p>H2 验证语句本身的筛选与赋值语义，不替代 MySQL / PostgreSQL 的接受证据；
 * 语句取自 Mapper 注解，防止测到另一份 SQL。</p>
 *
 * @author zhouxinlei
 * @since 2026-12-24
 */
class ApplicationClientSecretRetireGraceStatementTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 24, 17, 25, 0);
    private static final LocalDateTime GRACE_DEADLINE = NOW.plusHours(24);

    @Test
    void earlierExpiryIsRaisedToTheGraceDeadlineAndLaterExpiryIsKept() throws Exception {
        JdbcDataSource source = database();
        // 原到期早于宽限截止（含恰好为 NULL 的存量行）：补到宽限截止。
        insert(source, 1L, "app-a", "ACTIVE", NOW.plusMinutes(30));
        insert(source, 2L, "app-a", "ACTIVE", null);
        // 原到期晚于宽限截止：保留原到期（宽限改不动它，T-30 轮换的窗口就是原剩余时间）。
        insert(source, 3L, "app-a", "ACTIVE", NOW.plusDays(30));

        assertThat(retire(source, "app-a", GRACE_DEADLINE)).isEqualTo(3);
        assertThat(expiresAt(source, 1L)).isEqualTo(GRACE_DEADLINE);
        assertThat(expiresAt(source, 2L)).isEqualTo(GRACE_DEADLINE);
        assertThat(expiresAt(source, 3L)).isEqualTo(NOW.plusDays(30));
        assertThat(statuses(source))
                .containsEntry(1L, "RETIRING")
                .containsEntry(2L, "RETIRING")
                .containsEntry(3L, "RETIRING");
    }

    @Test
    void alreadyRetiringAndRevokedRowsAreNotTouched() throws Exception {
        JdbcDataSource source = database();
        // 既有 RETIRING（此前轮换写入的宽限截止）与新 REVOKED 行：语句不得回溯或触碰。
        insert(source, 1L, "app-a", "RETIRING", NOW.plusDays(5));
        insert(source, 2L, "app-a", "REVOKED", null);
        insert(source, 3L, "app-b", "ACTIVE", NOW.plusMinutes(30));

        assertThat(retire(source, "app-a", GRACE_DEADLINE)).isZero();
        assertThat(expiresAt(source, 1L)).isEqualTo(NOW.plusDays(5));
        assertThat(statuses(source))
                .containsEntry(1L, "RETIRING")
                .containsEntry(2L, "REVOKED")
                .containsEntry(3L, "ACTIVE");
    }

    private int retire(JdbcDataSource source, String appId, LocalDateTime graceDeadline) throws Exception {
        Method statement = ApplicationClientSecretMapper.class
                .getMethod("retireActiveWithGracePeriod", String.class, LocalDateTime.class);
        String sql = String.join(" ", statement.getAnnotation(Update.class).value())
                .replace("#{appId}", "?").replace("#{graceDeadline}", "?");
        try (Connection connection = source.getConnection();
             PreparedStatement update = connection.prepareStatement(sql)) {
            // 占位符按 SQL 中出现顺序绑定：graceDeadline 出现三次，appId 在 WHERE 里最后。
            update.setTimestamp(1, Timestamp.valueOf(graceDeadline));
            update.setTimestamp(2, Timestamp.valueOf(graceDeadline));
            update.setTimestamp(3, Timestamp.valueOf(graceDeadline));
            update.setString(4, appId);
            return update.executeUpdate();
        }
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

    private void insert(JdbcDataSource source, long id, String appId, String status, LocalDateTime expiresAt)
            throws SQLException {
        try (Connection connection = source.getConnection(); PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO sys_application_client_secret (id, tenant_id, app_id, secret_hash, status, expires_at, issued_at) "
                        + "VALUES (?, 'tenant-a', ?, 'hash', ?, ?, ?)")) {
            statement.setLong(1, id);
            statement.setString(2, appId);
            statement.setString(3, status);
            statement.setTimestamp(4, expiresAt == null ? null : Timestamp.valueOf(expiresAt));
            statement.setTimestamp(5, Timestamp.valueOf(NOW.minusDays(2)));
            statement.executeUpdate();
        }
    }

    private LocalDateTime expiresAt(JdbcDataSource source, long id) throws SQLException {
        try (Connection connection = source.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT expires_at FROM sys_application_client_secret WHERE id = ?")) {
            statement.setLong(1, id);
            try (ResultSet rows = statement.executeQuery()) {
                rows.next();
                Timestamp timestamp = rows.getTimestamp(1);
                return timestamp == null ? null : timestamp.toLocalDateTime();
            }
        }
    }

    private Map<Long, String> statuses(JdbcDataSource source) throws SQLException {
        Map<Long, String> result = new LinkedHashMap<>();
        try (Connection connection = source.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT id, status FROM sys_application_client_secret ORDER BY id");
             ResultSet rows = statement.executeQuery()) {
            while (rows.next()) {
                result.put(rows.getLong(1), rows.getString(2));
            }
        }
        return result;
    }
}
