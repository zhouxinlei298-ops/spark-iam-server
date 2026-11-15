package com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter;

import java.util.Optional;
import com.github.sparkzxl.oauth.administration.principal.application.port.PublicAccountRecoveryContact;
import org.springframework.stereotype.Component;

/**
 * 恢复用途的受控揭示适配未完成前拒绝读取；禁止以原始用户列或 MFA 用途冒充恢复授权。
 *
 * @author zhouxinlei
 * @since 2026-10-19
 */
@Component
public class UnavailablePublicAccountRecoveryContact implements PublicAccountRecoveryContact {
    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<String> verifiedEmail(String tenant, Long subjectId) {
        return Optional.empty();
    }
}
