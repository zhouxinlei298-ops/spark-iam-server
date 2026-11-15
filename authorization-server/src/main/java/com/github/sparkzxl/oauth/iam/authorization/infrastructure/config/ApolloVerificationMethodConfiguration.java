package com.github.sparkzxl.oauth.iam.authorization.infrastructure.config;

import com.github.sparkzxl.iam.authentication.VerificationMethodHandler;
import com.github.sparkzxl.iam.authentication.VerificationMethodRegistry;
import com.github.sparkzxl.iam.webauthn.WebAuthnCeremonyService;
import com.github.sparkzxl.iam.webauthn.WebAuthnChallengeStore;
import com.github.sparkzxl.iam.webauthn.WebAuthnCredentialStore;
import com.github.sparkzxl.iam.webauthn.WebAuthnVerificationMethodHandler;
import java.util.List;
import com.github.sparkzxl.oauth.iam.authorization.application.port.WebAuthnRelyingPartyPort;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * <p>
 * 装配 Apollo 附加验证 Handler 注册表。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-11 13:00:00
 */
@Configuration
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class ApolloVerificationMethodConfiguration {

    /**
     * 装配附加验证方法注册表。
     *
     * @param handlers 附加验证处理器集合
     * @return 注册表
     */
    @Bean
    @ConditionalOnMissingBean(VerificationMethodRegistry.class)
    public VerificationMethodRegistry verificationMethodRegistry(List<VerificationMethodHandler> handlers) {
        return new VerificationMethodRegistry(handlers);
    }

    /**
     * 装配主体绑定的 WebAuthn 第二因素处理器（W1）。
     *
     * <p>与第一因素 Passkey 认证不同：该处理器要求已认证主体，challenge 携带
     * allowCredentials 并要求 userVerification=required。RP 配置缺失时 fail-closed，
     * 不回退到全局默认 RP。</p>
     * <p>RP 解析器是本应用配置类提供的必需构造依赖，不参与 {@code @ConditionalOnBean}
     * 预判；配置类解析顺序可能早于其 bean 定义注册，把它放入条件会在运行时误判为缺失。</p>
     *
     * @param ceremonyService WebAuthn ceremony 服务
     * @param credentialStore 凭据存储
     * @param challengeStore  challenge 存储
     * @param rpPort          租户 / 客户端 RP 配置读取端口
     * @return WebAuthn 第二因素处理器
     */
    @Bean
    @ConditionalOnMissingBean(WebAuthnVerificationMethodHandler.class)
    @ConditionalOnBean({WebAuthnCeremonyService.class, WebAuthnCredentialStore.class,
            WebAuthnChallengeStore.class})
    public VerificationMethodHandler webAuthnVerificationMethodHandler(
            WebAuthnCeremonyService ceremonyService,
            WebAuthnCredentialStore credentialStore,
            WebAuthnChallengeStore challengeStore,
            WebAuthnRelyingPartyPort rpPort) {
        return new WebAuthnVerificationMethodHandler(ceremonyService, credentialStore,
                challengeStore, (tenantId, clientId) -> rpPort.resolve(tenantId, clientId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "webauthn rp configuration is unavailable")));
    }
}
