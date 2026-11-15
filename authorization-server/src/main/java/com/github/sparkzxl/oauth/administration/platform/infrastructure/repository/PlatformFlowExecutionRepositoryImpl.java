package com.github.sparkzxl.oauth.administration.platform.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.PlatformFlowExecutionRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.PlatformFlowExecution;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.PlatformFlowExecutionMapper;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 平台Flow执行步骤 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-02 16:29:50
 */
@Repository
public class PlatformFlowExecutionRepositoryImpl extends ServiceImpl<PlatformFlowExecutionMapper, PlatformFlowExecution> implements PlatformFlowExecutionRepository {

}
