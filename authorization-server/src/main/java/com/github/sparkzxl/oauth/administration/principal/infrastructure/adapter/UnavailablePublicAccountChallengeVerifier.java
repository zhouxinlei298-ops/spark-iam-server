package com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter;

import com.github.sparkzxl.oauth.administration.principal.application.model.PublicAccountChallengeVO;
import com.github.sparkzxl.oauth.administration.principal.application.port.PublicAccountChallengeVerifier;
import org.springframework.stereotype.Component;

/**
 * 未选定挑战供应商时的默认拒绝适配器，不提供生产绕过配置。
 *
 * <p>供应商选定后由真实服务端验证适配器替换本装配；本地成功路径仅通过测试构件验证。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-19
 */
@Component
public class UnavailablePublicAccountChallengeVerifier implements PublicAccountChallengeVerifier {
    /**
     * {@inheritDoc}
     */
    @Override
    public PublicAccountChallengeVO issue(String tenant, String purpose, String flowId, String action) {
        return null;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean verify(String tenant, String purpose, String flowId, String action,
                          String response, String clientAddress) {
        return false;
    }
}
