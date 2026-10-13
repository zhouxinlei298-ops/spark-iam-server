package org.apollo.oauth.administration.organization.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.apollo.oauth.administration.organization.domain.repository.EnterpriseCaRepository;
import org.apollo.oauth.administration.organization.infrastructure.entity.EnterpriseCa;
import org.apollo.oauth.administration.organization.infrastructure.mapper.EnterpriseCaMapper;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 企业CA信息表 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2025-08-26
 */
@Repository
public class EnterpriseCaRepositoryImpl extends ServiceImpl<EnterpriseCaMapper, EnterpriseCa> implements EnterpriseCaRepository {

}
