package com.github.sparkzxl.oauth.administration.platform.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.FlowResolutionAuditRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.FlowResolutionAudit;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.FlowResolutionAuditMapper;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * Flow解析审计 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-02 17:37:38
 */
@Repository
public class FlowResolutionAuditRepositoryImpl extends ServiceImpl<FlowResolutionAuditMapper, FlowResolutionAudit> implements FlowResolutionAuditRepository {

}
