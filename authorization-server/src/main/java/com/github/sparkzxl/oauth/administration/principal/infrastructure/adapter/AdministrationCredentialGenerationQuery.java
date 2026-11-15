package com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter;

import com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.ExplicitTenantUserMapper;
import com.github.sparkzxl.oauth.administration.shared.contract.identity.CredentialGenerationQuery;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 用户凭据世代的权威数据库投影，不依赖请求 ThreadLocal，不缓存或回退。
 * 仅允许在重置事务提交后可见的主库上部署此查询；挂起外层事务，避免复用旧快照。
 *
 * @author zhouxinlei
 * @since 2026-10-20
 */
@Component
public class AdministrationCredentialGenerationQuery implements CredentialGenerationQuery {

    private final ExplicitTenantUserMapper userMapper;

    /**
     * 注入同库专用投影 Mapper。
     *
     * @param userMapper 用户持久化 Mapper
     */
    public AdministrationCredentialGenerationQuery(ExplicitTenantUserMapper userMapper) {
        this.userMapper = userMapper;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(
            propagation = Propagation.NOT_SUPPORTED)
    public long currentGeneration(String tenantId, String subjectId) {
        if (tenantId == null || !tenantId.matches("[A-Za-z0-9_-]{1,64}")
                || subjectId == null || !subjectId.matches("[1-9][0-9]{0,18}")) {
            return 0;
        }
        final long id;
        try {
            id = Long.parseLong(subjectId);
        } catch (NumberFormatException invalidSubject) {
            return 0;
        }
        Long generation = userMapper.selectCurrentCredentialGeneration(tenantId, id);
        return generation != null && generation > 0 ? generation : 0;
    }
}
