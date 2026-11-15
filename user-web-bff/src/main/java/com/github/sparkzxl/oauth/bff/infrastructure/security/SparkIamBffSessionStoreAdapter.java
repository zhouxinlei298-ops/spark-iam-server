package com.github.sparkzxl.oauth.bff.infrastructure.security;

import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.oauth2.client.token.OAuth2TokenResponse;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * SparkIamBFF会话存储适配器。
 *
 * @author zhouxinlei
 * @since 2026-09-05
 */
public final class SparkIamBffSessionStoreAdapter
        implements com.github.sparkzxl.iam.bff.BffSessionStore {

    public static final String IDENTITY_ATTRIBUTE = "apollo.identity";
    public static final String REGISTRATION_ID_ATTRIBUTE = "apollo.registrationId";
    public static final String ACCESS_TOKEN_ATTRIBUTE = "apollo.accessToken";
    public static final String REFRESH_TOKEN_ATTRIBUTE = "apollo.refreshToken";
    public static final String TOKEN_TYPE_ATTRIBUTE = "apollo.tokenType";
    public static final String ACCESS_TOKEN_EXPIRES_AT_ATTRIBUTE = "apollo.accessTokenExpiresAt";
    public static final String SCOPES_ATTRIBUTE = "apollo.scopes";
    public static final String SELECTED_TENANT_ID_ATTRIBUTE = "apollo.selectedTenantId";
    /**
     * 服务端保存的 OIDC ID Token；只随服务端会话存储，不下发浏览器。
     */
    public static final String ID_TOKEN_ATTRIBUTE = "apollo.idToken";

    private final BffSessionStore delegate;

    /**
     * SparkIamBffSessionStoreAdapter构造器。
     *
     * @param delegate delegate参数
     */
    public SparkIamBffSessionStoreAdapter(BffSessionStore delegate) {
        this.delegate = Objects.requireNonNull(delegate, "delegate must not be null");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void save(com.github.sparkzxl.iam.bff.BffSession session) {
        BffSession apolloSession = toApolloSession(session);
        delegate.saveSession(apolloSession);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public com.github.sparkzxl.iam.bff.BffSession find(String sessionId) {
        return delegate.findSession(sessionId)
                .map(SparkIamBffSessionStoreAdapter::toSparkSession)
                .orElse(null);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void revoke(String sessionId) {
        delegate.removeSession(sessionId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean touch(String sessionId, Instant newExpiresAt) {
        return delegate.touchSession(sessionId, newExpiresAt);
    }

    private static BffSession toApolloSession(com.github.sparkzxl.iam.bff.BffSession session) {
        if (session == null) {
            throw new IllegalArgumentException("SparkIAM BFF session is required");
        }
        Map<String, Object> attributes = session.attributes();
        Object identityAttribute = attributes.get(IDENTITY_ATTRIBUTE);
        if (!(identityAttribute instanceof AuthenticatedIdentity)) {
            throw new IllegalArgumentException(
                    "SparkIAM BFF session requires Apollo's authenticated identity attribute");
        }
        String registrationId = requiredText(attributes.get(REGISTRATION_ID_ATTRIBUTE), "registrationId");
        String accessToken = optionalText(attributes.get(ACCESS_TOKEN_ATTRIBUTE));
        String refreshToken = optionalText(attributes.get(REFRESH_TOKEN_ATTRIBUTE));
        String tokenType = optionalText(attributes.get(TOKEN_TYPE_ATTRIBUTE));
        Object expiresAtAttribute = attributes.get(ACCESS_TOKEN_EXPIRES_AT_ATTRIBUTE);
        Instant accessTokenExpiresAt = expiresAtAttribute instanceof Instant
                ? (Instant) expiresAtAttribute : null;
        @SuppressWarnings("unchecked")
        java.util.Set<String> scopes = attributes.get(SCOPES_ATTRIBUTE) instanceof java.util.Set
                ? (java.util.Set<String>) attributes.get(SCOPES_ATTRIBUTE) : Collections.emptySet();
        OAuth2TokenResponse tokenResponse = new OAuth2TokenResponse(accessToken, refreshToken, tokenType,
                accessTokenExpiresAt, scopes, Collections.emptyMap());
        String selectedTenantId = optionalText(attributes.get(SELECTED_TENANT_ID_ATTRIBUTE));
        String idToken = optionalText(attributes.get(ID_TOKEN_ATTRIBUTE));
        return BffSession.from(session.sessionId(), (AuthenticatedIdentity) identityAttribute,
                registrationId, session.csrfToken(), tokenResponse, session.expiresAt(), selectedTenantId,
                null, null, null, null, null, idToken);
    }

    private static com.github.sparkzxl.iam.bff.BffSession toSparkSession(BffSession session) {
        Map<String, Object> attributes = new LinkedHashMap<>();
        attributes.put(IDENTITY_ATTRIBUTE, session.identity());
        attributes.put(REGISTRATION_ID_ATTRIBUTE, session.registrationId());
        attributes.put(ACCESS_TOKEN_ATTRIBUTE, session.accessToken());
        attributes.put(REFRESH_TOKEN_ATTRIBUTE, session.refreshToken());
        attributes.put(TOKEN_TYPE_ATTRIBUTE, session.tokenType());
        attributes.put(ACCESS_TOKEN_EXPIRES_AT_ATTRIBUTE, session.accessTokenExpiresAt());
        attributes.put(SCOPES_ATTRIBUTE, session.scopes());
        attributes.put(SELECTED_TENANT_ID_ATTRIBUTE, session.selectedTenantId());
        attributes.put(ID_TOKEN_ATTRIBUTE, session.idToken());
        return new com.github.sparkzxl.iam.bff.BffSession(session.sessionId(),
                session.identity().principal().subject(), Instant.now(), session.expiresAt(),
                session.csrfToken(), attributes);
    }

    private static String requiredText(Object value, String name) {
        String text = optionalText(value);
        if (text == null) {
            throw new IllegalArgumentException("SparkIAM BFF session attribute " + name + " is required");
        }
        return text;
    }

    private static String optionalText(Object value) {
        return value instanceof String && !((String) value).trim().isEmpty() ? (String) value : null;
    }
}
