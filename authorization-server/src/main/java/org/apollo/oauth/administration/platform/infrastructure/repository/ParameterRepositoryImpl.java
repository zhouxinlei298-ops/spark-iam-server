package org.apollo.oauth.administration.platform.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.apollo.oauth.administration.platform.domain.repository.ParameterRepository;
import org.apollo.oauth.administration.platform.infrastructure.entity.Parameter;
import org.apollo.oauth.administration.platform.infrastructure.mapper.ParameterMapper;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 系统参数 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
@Repository
public class ParameterRepositoryImpl extends ServiceImpl<ParameterMapper, Parameter> implements ParameterRepository {
}
