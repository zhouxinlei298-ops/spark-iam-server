package com.github.sparkzxl.oauth.administration.platform.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.PlatformFlowDefinitionRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.PlatformFlowDefinition;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.PlatformFlowDefinitionMapper;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 平台Flow定义 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-02 16:29:50
 */
@Repository
public class PlatformFlowDefinitionRepositoryImpl extends ServiceImpl<PlatformFlowDefinitionMapper, PlatformFlowDefinition> implements PlatformFlowDefinitionRepository {

}
