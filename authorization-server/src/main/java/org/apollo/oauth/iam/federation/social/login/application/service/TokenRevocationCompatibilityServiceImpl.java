package org.apollo.oauth.iam.federation.social.login.application.service;

import com.github.sparkzxl.core.util.ArgumentAssert;
import com.github.sparkzxl.iam.server.revocation.TokenRevocationHandler;
import com.github.sparkzxl.iam.server.revocation.TokenRevocationRequest;
import com.github.sparkzxl.iam.server.token.AuthorizationService;
import com.github.sparkzxl.iam.server.token.AuthorizationTokenType;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

/**
 * 令牌RevocationCompatibility服务实现。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Service
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class TokenRevocationCompatibilityServiceImpl implements TokenRevocationCompatibilityService {

    private final TokenRevocationHandler tokenRevocationHandler;

    /**
     * TokenRevocationCompatibilityServiceImpl构造器。
     *
     * @param authorizationService 授权服务参数
     */
    public TokenRevocationCompatibilityServiceImpl(AuthorizationService authorizationService) {
        this.tokenRevocationHandler = new TokenRevocationHandler(authorizationService);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean revoke(String accessToken) {
        ArgumentAssert.notEmpty(accessToken, "Token参数不能为空");
        return tokenRevocationHandler.revoke(new TokenRevocationRequest(accessToken, AuthorizationTokenType.ACCESS_TOKEN.value()));
    }
}
