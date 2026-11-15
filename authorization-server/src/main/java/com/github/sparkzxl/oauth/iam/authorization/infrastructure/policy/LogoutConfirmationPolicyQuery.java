package com.github.sparkzxl.oauth.iam.authorization.infrastructure.policy;

import com.github.sparkzxl.iam.core.oauth2.LogoutConfirmationPolicy;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 客户端退出确认策略查询。
 *
 * <p>读取 {@code sys_application_client_policy.logout_confirmation_policy}：没有行或值为空白时返回
 * {@code null}（视为未配置）；行存在但值非法时按失败关闭解析为
 * {@code CONFIRMATION_REQUIRED}；旧值 {@code TRUSTED_INTENT_ALLOWED} 在迁移完成前按
 * {@code CONFIRMATION_NOT_REQUIRED} 解析。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-09
 */
@Repository
public class LogoutConfirmationPolicyQuery {

    private final JdbcTemplate jdbcTemplate;

    /**
     * 创建查询。
     *
     * @param jdbcTemplate JDBC 模板
     */
    public LogoutConfirmationPolicyQuery(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * 查询指定客户端的退出策略。
     *
     * @param clientId 客户端
     * @return 策略；未登记或值为空白时返回 {@code null}
     */
    public LogoutConfirmationPolicy find(String clientId) {
        if (clientId == null || clientId.trim().isEmpty()) {
            return null;
        }
        List<String> values = jdbcTemplate.queryForList(
                "SELECT logout_confirmation_policy FROM sys_application_client_policy "
                        + "WHERE app_id = ? LIMIT 1", String.class, clientId);
        if (values.isEmpty() || values.get(0) == null || values.get(0).trim().isEmpty()) {
            return null;
        }
        return LogoutConfirmationPolicy.fromProperty(values.get(0));
    }
}
