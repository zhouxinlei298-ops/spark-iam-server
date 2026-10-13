package org.apollo.oauth.administration.platform.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.apollo.oauth.administration.platform.domain.repository.OssPublicationTenantRepository;
import org.apollo.oauth.administration.platform.infrastructure.entity.OssPublicationTenant;
import org.apollo.oauth.administration.platform.infrastructure.mapper.OssPublicationTenantMapper;
import org.springframework.stereotype.Repository;

/**
 * OSS发布目标租户范围 仓储实现类
 *
 * @author zhouxinlei
 * @see OssPublicationTenantRepository
 * @since 2026-10-06 22:02:58
 */
@Repository
public class OssPublicationTenantRepositoryImpl
        extends ServiceImpl<OssPublicationTenantMapper, OssPublicationTenant>
        implements OssPublicationTenantRepository {
}
