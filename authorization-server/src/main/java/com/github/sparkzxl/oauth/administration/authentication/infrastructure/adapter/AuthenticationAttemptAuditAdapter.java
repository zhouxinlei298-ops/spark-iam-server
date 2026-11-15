package com.github.sparkzxl.oauth.administration.authentication.infrastructure.adapter;

import java.time.LocalDateTime;
import com.github.sparkzxl.oauth.administration.authentication.application.port.AuthenticationAttemptAuditPort;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.ClientAuthAttemptRepository;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.ClientAuthAttempt;
import org.springframework.stereotype.Component;

/**
 * Persists attempt history inside its owning domain.
 *
 * @author zhouxinlei
 * @since 2026-10-23
 */
@Component
public class AuthenticationAttemptAuditAdapter implements AuthenticationAttemptAuditPort {
    private final ClientAuthAttemptRepository repository;

    public AuthenticationAttemptAuditAdapter(ClientAuthAttemptRepository repository) {
        this.repository = repository;
    }

    @Override
    public void record(String tenantId, String appId, String identifier, String identifierType,
                       String attemptType, boolean success) {
        repository.saveAuditAttempt(new ClientAuthAttempt().setTenantId(tenantId).setAppId(appId)
                .setIdentifier(identifier).setIdentifierType(identifierType).setAttemptType(attemptType)
                .setSuccess(success).setOccurredAt(LocalDateTime.now()));
    }
}
