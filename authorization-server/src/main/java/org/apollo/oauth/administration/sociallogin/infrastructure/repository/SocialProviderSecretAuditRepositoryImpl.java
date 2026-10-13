package org.apollo.oauth.administration.sociallogin.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.apollo.oauth.administration.sociallogin.domain.repository.SocialProviderSecretAuditRepository;
import org.apollo.oauth.administration.sociallogin.infrastructure.entity.SocialProviderSecretAudit;
import org.apollo.oauth.administration.sociallogin.infrastructure.mapper.SocialProviderSecretAuditMapper;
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
