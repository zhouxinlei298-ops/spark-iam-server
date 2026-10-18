package org.apollo.oauth.administration.principal.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.apollo.oauth.administration.principal.domain.repository.EnterpriseAuthRepository;
import org.apollo.oauth.administration.principal.infrastructure.entity.EnterpriseAuth;
import org.apollo.oauth.administration.principal.infrastructure.mapper.EnterpriseAuthMapper;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 企业认证信息 仓储实现类
 * </p>
 *
 * @author lianghaibo
 * @since 2023-11-14
 */
@Repository
public class EnterpriseAuthRepositoryImpl extends ServiceImpl<EnterpriseAuthMapper, EnterpriseAuth> implements EnterpriseAuthRepository {

}
