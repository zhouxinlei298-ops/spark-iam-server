package org.apollo.oauth.administration.organization.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.apollo.oauth.administration.organization.domain.repository.EnterpriseQualificationRepository;
import org.apollo.oauth.administration.organization.infrastructure.entity.EnterpriseQualification;
import org.apollo.oauth.administration.organization.infrastructure.mapper.EnterpriseQualificationMapper;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 企业资质 仓储实现类
 * </p>
 *
 * @author lxy
 * @since 2024-09-03
 */
@Repository
public class EnterpriseQualificationRepositoryImpl extends ServiceImpl<EnterpriseQualificationMapper, EnterpriseQualification> implements EnterpriseQualificationRepository {

}
