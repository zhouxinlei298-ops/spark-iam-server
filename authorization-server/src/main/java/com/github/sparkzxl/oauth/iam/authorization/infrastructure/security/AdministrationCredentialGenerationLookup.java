package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

import com.github.sparkzxl.iam.core.user.CredentialGenerationLookup;
import com.github.sparkzxl.oauth.administration.shared.contract.identity.CredentialGenerationQuery;
import org.springframework.stereotype.Component;

/**
 * 将管理面的在线世代契约适配到 SparkIAM；不注册校验器或自动启用严格模式。
 * 严格模式仍需所有实际消费入口覆盖和运行时就绪门禁。
 *
 * @author zhouxinlei
 * @since 2026-10-20
 */
@Component
public class AdministrationCredentialGenerationLookup implements CredentialGenerationLookup {
    private final CredentialGenerationQuery generations;

    /**
     * 注入管理面稳定契约，协议面不访问用户表或仓储实现。
     *
     * @param generations 无缓存权威在线查询
     */
    public AdministrationCredentialGenerationLookup(CredentialGenerationQuery generations) {
        this.generations = generations;
    }

    /** {@inheritDoc} */
    @Override
    public long currentGeneration(String tenantId, String subject) {
        return generations.currentGeneration(tenantId, subject);
    }
}
