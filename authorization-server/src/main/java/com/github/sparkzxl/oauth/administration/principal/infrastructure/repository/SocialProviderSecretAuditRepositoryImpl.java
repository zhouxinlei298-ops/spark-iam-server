package com.github.sparkzxl.oauth.administration.principal.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.SocialProviderSecretAuditRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.SocialProviderSecretAudit;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.SocialProviderSecretAuditMapper;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 社交供应商密钥审计 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-18 18:52:37
 */
@Repository
public class SocialProviderSecretAuditRepositoryImpl extends ServiceImpl<SocialProviderSecretAuditMapper, SocialProviderSecretAudit> implements SocialProviderSecretAuditRepository {

}
