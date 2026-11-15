package com.github.sparkzxl.oauth.iam.authorization.domain.repository;

import java.util.List;
import java.util.Optional;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.AuthorizationSocialProviderSnapshot;
import com.github.sparkzxl.oauth.sharedkernel.identity.TenantId;

/**
 * 授权子域内部的社交提供者富快照端口。
 *
 * <p>这是授权子域自身的 domain port，返回的 {@link AuthorizationSocialProviderSnapshot}
 * 包含已解析密钥并构建好的 {@code SocialLoginProvider}（含 OAuth 授权/token/userinfo 端点、
 * 实际密钥、Scope），可直接用于发起 OAuth2 授权流程。</p>
 *
 * <p><b>使用主体</b>：社交登录主流程（发起授权请求、回调处理）、
 * 授权交互服务（授权决策需要 provider 元数据和 allowedScopes）。
 * 这些场景必须在请求中携带实际密钥。</p>
 *
 * <p>不需要密钥的场景（登录页渲染、账号绑定查询）应使用
 * {@link com.github.sparkzxl.oauth.administration.shared.contract.sociallogin.SocialProviderFacade}
 * 这一未解析密钥的跨子域只读契约，该接口返回的快照只包含密钥引用名，不暴露密钥明文。</p>
 *
 * @author zhouxinlei
 * @see AuthorizationSocialProviderSnapshot 密钥已解析的授权域富快照
 * @since 2026-10-08
 */
public interface AuthorizationSocialProviderFacade {

    /**
     * 按提供者公开标识查询已启用的社交提供者富快照。
     *
     * @param providerId 提供者公开标识（如 {@code spc_42}）
     * @return 密钥已解析的富快照；不存在或未就绪时为空
     */
    Optional<AuthorizationSocialProviderSnapshot> findEnabledByProviderId(String providerId);

    /**
     * 按提供者公开标识查询校验是否存在
     *
     * @param providerId 提供者公开标识（如 {@code spc_42}）
     * @param tenantId   租户标识
     * @return boolean
     */
    boolean checkExistByProviderId(String providerId, TenantId tenantId);

    /**
     * 按租户查询所有已启用的社交提供者富快照。
     *
     * @param tenantId 租户标识
     * @return 密钥已解析的富快照列表；无匹配时返回空列表
     */
    List<AuthorizationSocialProviderSnapshot> findEnabledByTenantId(TenantId tenantId);
}
