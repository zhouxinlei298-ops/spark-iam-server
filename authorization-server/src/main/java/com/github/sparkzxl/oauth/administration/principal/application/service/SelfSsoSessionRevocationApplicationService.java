package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.github.sparkzxl.iam.sso.SsoSessionService;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.shared.application.port.AuthenticatedUserContext;
import com.github.sparkzxl.oauth.administration.shared.contract.identity.TenantSubjectIndexKeyFactory;
import org.springframework.stereotype.Service;

/**
 * <p>
 * 登录用户自服务 SSO 会话撤销
 * </p>
 * <p>
 * 撤销当前登录用户在当前租户下的全部 SSO 登录会话。撤销范围由租户主体索引键限定：
 * 其他租户的 SSO 会话、BFF 应用会话（含受信设备）以及 sys_mfa_trusted_device 均不受影响。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-22
 */
@Slf4j
@Service
public class SelfSsoSessionRevocationApplicationService {

    private final SsoSessionService ssoSessionService;
    private final TenantSubjectIndexKeyFactory subjectIndexKeyFactory;
    private final AuthenticatedUserContext authenticatedUserContext;

    /**
     * SelfSsoSessionRevocationApplicationService构造器。
     *
     * @param ssoSessionService        SSO会话服务参数
     * @param subjectIndexKeyFactory   主体Index键工厂参数
     * @param authenticatedUserContext authenticated用户上下文参数
     */
    public SelfSsoSessionRevocationApplicationService(SsoSessionService ssoSessionService,
                                                      TenantSubjectIndexKeyFactory subjectIndexKeyFactory,
                                                      AuthenticatedUserContext authenticatedUserContext) {
        this.ssoSessionService = ssoSessionService;
        this.subjectIndexKeyFactory = subjectIndexKeyFactory;
        this.authenticatedUserContext = authenticatedUserContext;
    }

    /**
     * 撤销当前用户在当前租户下的全部 SSO 会话。
     *
     * <p>主体与租户一律取自登录上下文，不接受前端传入；索引键复用
     * {@link TenantSubjectIndexKeyFactory}，与 SSO 会话创建时的主体索引保持同一棵哈希树。</p>
     *
     * @return 实际撤销的 SSO 会话数量
     */
    public int revokeAllCurrentTenantSessions() {
        String subject = authenticatedUserContext.requiredSubject();
        String tenantId = authenticatedUserContext.requiredTenantId();
        int revokedCount = ssoSessionService.revokeByPrincipal(subjectIndexKeyFactory.create(tenantId, subject));
        log.info("Self-service SSO session revocation completed | tenantId={} subject={} revokedSessions={}",
                tenantId, subject, revokedCount);
        return revokedCount;
    }
}
