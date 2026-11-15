package com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter;

import com.github.sparkzxl.oauth.administration.principal.application.port.PublicPasswordResetCredentialRevoker;
import org.springframework.stereotype.Component;

/**
 * 现有同步撤销未验证版本隔离与幂等，默认拒绝；不把无能力或跳过执行报告为成功。
 *
 * @author zhouxinlei
 * @since 2026-10-19
 */
@Component
public class UnavailablePublicPasswordResetCredentialRevoker implements PublicPasswordResetCredentialRevoker {
    /**
     * {@inheritDoc}
     */
    @Override
    public boolean available() {
        return false;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void revoke(String tenantId, String flowId, Long subjectId, long credentialGeneration, long claimVersion) {
        throw new IllegalStateException("version-aware password reset revocation unavailable");
    }
}
