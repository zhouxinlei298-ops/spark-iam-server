package com.github.sparkzxl.oauth.iam.authorization.infrastructure.mapper;

import java.lang.reflect.Method;
import org.apache.ibatis.annotations.Update;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 用户附加验证凭据 Mapper 的持久化状态机契约测试。
 *
 * <p>这里的 SQL 是注解常量，用反射固定关键谓词可以防止重新绑定时再次只匹配
 * “未确认”行，从而遗漏历史停用行并触发用户级唯一键冲突。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
class UserVerificationCredentialMapperTest {

    @Test
    void pendingSecretEnrollmentOverwritesEveryNonActiveRow() throws Exception {
        String sql = updateSql("resetPendingEnrollment", String.class, Long.class, String.class,
                String.class, String.class, String.class, java.time.LocalDateTime.class);

        assertThat(sql)
                .contains("status = 'DISABLED'")
                .contains("verified_at = NULL")
                .contains("failure_count = 0")
                .contains("locked_until = NULL")
                .contains("last_used_at = NULL")
                .contains("status <> 'ACTIVE'");
    }

    @Test
    void pendingConfirmationActivationOnlyAcceptsUnverifiedDisabledRows() throws Exception {
        String sql = updateSql("activatePending", Long.class, java.time.LocalDateTime.class);

        assertThat(sql)
                .contains("status = 'ACTIVE'")
                .contains("status = 'DISABLED' AND verified_at IS NULL");
    }

    @Test
    void disableOnlyDeactivatesActiveRows() throws Exception {
        String sql = updateSql("disable", String.class, Long.class, String.class, String.class,
                java.time.LocalDateTime.class);

        assertThat(sql)
                .contains("status = 'DISABLED'")
                .contains("status = 'ACTIVE'");
    }

    private static String updateSql(String method, Class<?>... parameterTypes) throws Exception {
        Method declaredMethod = UserVerificationCredentialMapper.class
                .getDeclaredMethod(method, parameterTypes);
        Update update = declaredMethod.getAnnotation(Update.class);
        assertThat(update).as("%s 必须使用 @Update 声明状态迁移 SQL", method).isNotNull();
        return String.join(" ", update.value());
    }
}
