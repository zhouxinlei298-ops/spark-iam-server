package com.github.sparkzxl.oauth.administration.platform.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.PlatformFlowEdgeRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.PlatformFlowEdge;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.PlatformFlowEdgeMapper;
import org.springframework.stereotype.Repository;

/**
 * 平台流程连线仓储实现。
 *
 * @author zhouxinlei
 * @since 2026-08-04
 */
@Repository
public class PlatformFlowEdgeRepositoryImpl extends ServiceImpl<PlatformFlowEdgeMapper, PlatformFlowEdge>
        implements PlatformFlowEdgeRepository {
}
