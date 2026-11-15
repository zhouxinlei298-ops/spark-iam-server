package com.github.sparkzxl.oauth.bff.application.service;

import com.github.sparkzxl.iam.oidc.client.flow.OidcClientRegistrationRepository;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.bff.infrastructure.security.BffSession;
import com.github.sparkzxl.oauth.bff.infrastructure.security.BffTokenRevocation;

/**
 * BFF 会话持有的 OAuth Token 撤销支撑
 *
 * <p>本地登出与会话管理都要在会话终止时撤销其 Access/Refresh Token。两类入口共用本类，
 * 保证撤销语义一致：优先撤销 Refresh Token，撤销失败不阻塞会话删除，
 * 未被撤销的令牌仍受其自身有效期约束。</p>
 *
 * @author zhouxinlei
 * @see <a href="https://www.rfc-editor.org/rfc/rfc7009#section-2.1">RFC 7009 §2.1 Token Revocation</a>
 * @since 2026-09-22
 */
@Slf4j
public class BffSessionTokenRevocationSupport {

    private final BffTokenRevocation tokenRevocation;
    private final OidcClientRegistrationRepository registrationRepository;

    /**
     * BffSessionTokenRevocationSupport构造器。
     *
     * @param tokenRevocation        令牌Revocation参数
     * @param registrationRepository 注册Repository参数
     */
    public BffSessionTokenRevocationSupport(BffTokenRevocation tokenRevocation,
                                            OidcClientRegistrationRepository registrationRepository) {
        this.tokenRevocation = tokenRevocation;
        this.registrationRepository = registrationRepository;
    }

    /**
     * 撤销会话持有的令牌，失败不向上抛出
     *
     * <p>走授权服务器标准 RFC 7009 撤销端点；优先 Refresh Token，缺失时回退 Access Token。
     * 失败只记录告警：会话即将被删除，撤销失败不应阻断登出或会话管理操作。</p>
     *
     * @param session 即将终止的 BFF 会话
     */
    public void revokeQuietly(BffSession session) {
        if (session == null) {
            return;
        }
        try {
            String clientId = registrationRepository.findByRegistrationId(session.registrationId())
                    .map(registration -> registration.oauth2().clientId()).orElse(null);
            if (StringUtils.isNotBlank(session.refreshToken())) {
                tokenRevocation.revoke(session.refreshToken(), BffTokenRevocation.HINT_REFRESH_TOKEN, clientId);
            } else if (StringUtils.isNotBlank(session.accessToken())) {
                tokenRevocation.revoke(session.accessToken(), BffTokenRevocation.HINT_ACCESS_TOKEN, clientId);
            }
        } catch (RuntimeException exception) {
            log.warn("BFF token revocation failed during session termination | registrationId={} subject={} errorType={}",
                    session.registrationId(), session.subject(), exception.getClass().getSimpleName());
        }
    }
}
