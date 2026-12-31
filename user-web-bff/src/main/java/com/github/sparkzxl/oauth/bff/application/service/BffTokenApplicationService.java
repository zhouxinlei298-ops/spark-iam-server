package com.github.sparkzxl.oauth.bff.application.service;

import com.github.sparkzxl.iam.bff.BffCsrfTokenService;
import com.github.sparkzxl.iam.core.observability.IamEventCategory;
import com.github.sparkzxl.iam.core.observability.IamEventResult;
import com.github.sparkzxl.iam.core.observability.IamObservabilityEventListener;
import com.github.sparkzxl.iam.core.observability.IamObservabilityEvents;
import com.github.sparkzxl.iam.oauth2.client.token.OAuth2TokenClient;
import com.github.sparkzxl.iam.oauth2.client.token.OAuth2TokenRequest;
import com.github.sparkzxl.iam.oauth2.client.token.OAuth2TokenResponse;
import com.github.sparkzxl.iam.oidc.client.flow.OidcClientRegistration;
import com.github.sparkzxl.iam.oidc.client.flow.OidcClientRegistrationRepository;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.bff.domain.policy.BffObservabilityOperation;
import com.github.sparkzxl.oauth.bff.infrastructure.security.BffProperties;
import com.github.sparkzxl.oauth.bff.infrastructure.security.BffSession;
import com.github.sparkzxl.oauth.bff.infrastructure.security.BffSessionStore;

/**
 * BFF令牌应用服务。
 *
 * @author zhouxinlei
 * @since 2026-09-05
 */
@Slf4j
public class BffTokenApplicationService {

    private final BffProperties properties;
    private final BffSessionStore bffSessionStore;
    private final OidcClientRegistrationRepository registrationRepository;
    private final OAuth2TokenClient tokenClient;
    private final BffCsrfTokenService tokenService;
    private final IamObservabilityEventListener observabilityListener;

    /**
     * BffTokenApplicationService构造器。
     *
     * @param properties             BFF 配置属性，含令牌刷新提前量
     * @param bffSessionStore        BFF 会话存储
     * @param registrationRepository OIDC 客户端注册信息仓库
     * @param tokenClient            令牌端点客户端，用于刷新令牌
     * @param tokenService           CSRF 令牌服务
     * @param observabilityListener  可观测性事件监听器，可为空
     */
    public BffTokenApplicationService(BffProperties properties, BffSessionStore bffSessionStore,
                                      OidcClientRegistrationRepository registrationRepository,
                                      OAuth2TokenClient tokenClient, BffCsrfTokenService tokenService,
                                      IamObservabilityEventListener observabilityListener) {
        this.properties = properties;
        this.bffSessionStore = bffSessionStore;
        this.registrationRepository = registrationRepository;
        this.tokenClient = tokenClient;
        this.tokenService = tokenService;
        this.observabilityListener = observabilityListener == null
                ? IamObservabilityEventListener.NO_OP : observabilityListener;
    }

    /**
     * 刷新IfNecessary。
     *
     * @param session 当前会话，按访问令牌到期时间判断是否需要刷新
     * @return 刷新结果：无需刷新时沿用原会话，刷新失败时标记会话作废
     */
    public BffSessionRefreshResult refreshIfNecessary(BffSession session) {
        Instant now = Instant.now();
        if (session == null || !session.isSessionActive(now)) {
            return BffSessionRefreshResult.invalidated();
        }
        if (!requiresTokenRefresh(session, now)) {
            return BffSessionRefreshResult.resolved(session);
        }
        if (StringUtils.isBlank(session.refreshToken()) || tokenClient == null) {
            return discardUnrefreshableSession(session, "refresh_unavailable", null);
        }
        String lockValue = tokenService.generate();
        if (!bffSessionStore.tryAcquireRefreshLock(session.sessionId(), lockValue,
                properties.getRefreshLockTtl())) {
            Optional<BffSession> latest = bffSessionStore.findSession(session.sessionId());
            if (latest.isPresent() && !requiresTokenRefresh(latest.get(), Instant.now())) {
                return BffSessionRefreshResult.resolved(latest.get());
            }
            return BffSessionRefreshResult.deferred();
        }
        try {
            Optional<BffSession> latest = bffSessionStore.findSession(session.sessionId());
            if (!latest.isPresent()) {
                return BffSessionRefreshResult.invalidated();
            }
            if (!requiresTokenRefresh(latest.get(), Instant.now())) {
                return BffSessionRefreshResult.resolved(latest.get());
            }
            OidcClientRegistration registration = registrationRepository
                    .findByRegistrationId(latest.get().registrationId())
                    .orElseThrow(() -> new IllegalStateException("BFF OIDC registration is not configured"));
            OAuth2TokenResponse tokenResponse = tokenClient.exchange(
                    OAuth2TokenRequest.refreshToken(registration.oauth2(), latest.get().refreshToken())
                            .build());
            BffSession refreshed = latest.get().withTokenResponse(tokenResponse);
            if (!bffSessionStore.updateSessionIfSame(latest.get(), refreshed)) {
                return BffSessionRefreshResult.invalidated();
            }
            publishRefreshed(refreshed);
            return BffSessionRefreshResult.resolved(refreshed);
        } catch (RuntimeException exception) {
            return discardUnrefreshableSession(session, "token_refresh_failed", exception);
        } finally {
            bffSessionStore.releaseRefreshLock(session.sessionId(), lockValue);
        }
    }

    private void publishRefreshed(BffSession refreshed) {
        Map<String, String> attrs = IamObservabilityEvents.attributes();
        attrs.put("registrationId", refreshed.registrationId());
        attrs.put("subject", refreshed.identity().principal().subject());
        IamObservabilityEvents.publish(observabilityListener, IamEventCategory.AUTHORIZATION_PROTOCOL,
                BffObservabilityOperation.BFF_TOKEN_REFRESHED.value(), null, IamEventResult.SUCCESS, null,
                "BFF access token refreshed", attrs);
    }

    private boolean requiresTokenRefresh(BffSession session, Instant now) {
        Instant expiresAt = session.accessTokenExpiresAt();
        return expiresAt == null || !expiresAt.isAfter(now.plus(properties.getTokenRefreshSkew()));
    }

    private BffSessionRefreshResult discardUnrefreshableSession(BffSession session, String errorCode,
                                                                RuntimeException exception) {
        bffSessionStore.removeSessionIfSame(session);
        Map<String, String> attrs = IamObservabilityEvents.attributes();
        attrs.put("registrationId", session.registrationId());
        attrs.put("subject", session.identity().principal().subject());
        if (exception != null) {
            attrs.put("errorType", exception.getClass().getSimpleName());
            log.warn("BFF access token refresh failed | registrationId={} subject={} errorType={}",
                    session.registrationId(), session.identity().principal().subject(),
                    exception.getClass().getSimpleName());
        }
        IamObservabilityEvents.publish(observabilityListener, IamEventCategory.AUTHORIZATION_PROTOCOL,
                BffObservabilityOperation.BFF_TOKEN_REFRESH_FAILED.value(), null, IamEventResult.FAILURE, errorCode,
                "BFF access token refresh failed", attrs);
        return BffSessionRefreshResult.invalidated();
    }
}
