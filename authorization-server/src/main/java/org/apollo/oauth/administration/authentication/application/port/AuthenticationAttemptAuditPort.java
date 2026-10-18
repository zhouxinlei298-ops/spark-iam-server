package org.apollo.oauth.administration.authentication.application.port;

/** Authentication owns attempt history; callers supply no persistence models. */
public interface AuthenticationAttemptAuditPort {
    void record(String tenantId, String appId, String identifier, String identifierType,
                String attemptType, boolean success);
}
