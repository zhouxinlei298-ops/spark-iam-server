package org.apollo.oauth.administration.platform.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.apollo.oauth.administration.platform.domain.repository.PlatformFlowGroupRepository;
import org.apollo.oauth.administration.platform.infrastructure.entity.PlatformFlowGroup;
import org.apollo.oauth.administration.platform.infrastructure.mapper.PlatformFlowGroupMapper;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 平台Flow组定义 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-09-13
 */
@Repository
public class PlatformFlowGroupRepositoryImpl
        extends ServiceImpl<PlatformFlowGroupMapper, PlatformFlowGroup>
        implements PlatformFlowGroupRepository {

}
