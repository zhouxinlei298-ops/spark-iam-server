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
 * 过渡密钥到期整理语句只把「仍为 RETIRING 且已到期」的行置为 REVOKED：宽限内的行、ACTIVE 与 REVOKED 行、
 * 其他应用的行都不动，重复执行影响 0 行。
 *
 * <p>H2 验证的是语句本身的筛选语义，不替代 MySQL / PostgreSQL 的接受证据；语句取自 Mapper 注解，防止测到另一份 SQL。</p>
 *
 * @author zhouxinlei
 * @since 2026-12-09
 */
class ApplicationClientSecretExpiryTidyStatementTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 9, 12, 0, 0);

    @Test
    void onlyRetiringRowsPastTheirDeadlineOfTheGivenApplicationAreRevoked() throws Exception {
        JdbcDataSource source = database();
        // 已到期：清理。
        insert(source, 1L, "app-a", "RETIRING", NOW.minusSeconds(1));
        // 恰好到期：宽限已尽，同样清理。
        insert(source, 2L, "app-a", "RETIRING", NOW);
        // 宽限内：回滚仍可能恢复它，不动。
        insert(source, 3L, "app-a", "RETIRING", NOW.plusHours(20));
        // 已过期的当前密钥与已吊销的行不属于本语句的职责，不动。
        insert(source, 4L, "app-a", "ACTIVE", NOW.minusDays(1));
        insert(source, 5L, "app-a", "REVOKED", NOW.minusDays(1));
        // 其他应用：不动。
        insert(source, 6L, "app-b", "RETIRING", NOW.minusDays(1));

        assertThat(tidy(source, "app-a", NOW)).isEqualTo(2);
        assertThat(statuses(source))
                .containsEntry(1L, "REVOKED")
                .containsEntry(2L, "REVOKED")
                .containsEntry(3L, "RETIRING")
                .containsEntry(4L, "ACTIVE")
                .containsEntry(5L, "REVOKED")
                .containsEntry(6L, "RETIRING");
    }

    @Test
    void tidyingAgainHasNothingLeftToDo() throws Exception {
        JdbcDataSource source = database();
        insert(source, 1L, "app-a", "RETIRING", NOW.minusDays(1));

        assertThat(tidy(source, "app-a", NOW)).isEqualTo(1);
        assertThat(tidy(source, "app-a", NOW)).isZero();
        assertThat(statuses(source)).containsEntry(1L, "REVOKED");
    }

    @Test
    void rowsWhoseExpiryIsUnknownAreLeftAlone() throws Exception {
        // 到期时间缺失的行不属「已到期」：语句不得把未知到期当成已过期而批量吊销。
        JdbcDataSource source = database();
        insert(source, 1L, "app-a", "RETIRING", null);

        assertThat(tidy(source, "app-a", NOW)).isZero();
        assertThat(statuses(source)).containsEntry(1L, "RETIRING");
    }

    private int tidy(JdbcDataSource source, String appId, LocalDateTime now) throws Exception {
        Method statement = ApplicationClientSecretMapper.class
                .getMethod("revokeExpiredRetiring", String.class, LocalDateTime.class);
        String sql = String.join(" ", statement.getAnnotation(Update.class).value())
                .replace("#{appId}", "?").replace("#{now}", "?");
        try (Connection connection = source.getConnection();
             PreparedStatement update = connection.prepareStatement(sql)) {
            update.setString(1, appId);
            update.setTimestamp(2, Timestamp.valueOf(now));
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
