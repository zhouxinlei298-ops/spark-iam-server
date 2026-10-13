package org.apollo.oauth.administration.organization.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.apollo.oauth.administration.organization.domain.repository.EnterpriseSubjectRepository;
import org.apollo.oauth.administration.organization.infrastructure.entity.EnterpriseSubject;
import org.apollo.oauth.administration.organization.infrastructure.mapper.EnterpriseSubjectMapper;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 企业基本户信息 仓储实现类
 * </p>
 *
 * @author lxy
 * @since 2024-09-03
 */
@Repository
public class EnterpriseSubjectRepositoryImpl extends ServiceImpl<EnterpriseSubjectMapper, EnterpriseSubject> implements EnterpriseSubjectRepository {

}
