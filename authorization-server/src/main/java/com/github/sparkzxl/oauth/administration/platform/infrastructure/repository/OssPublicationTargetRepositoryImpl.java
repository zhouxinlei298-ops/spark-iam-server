package com.github.sparkzxl.oauth.administration.platform.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.OssPublicationTargetRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.OssPublicationTarget;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.OssPublicationTargetMapper;
import org.springframework.stereotype.Repository;

/**
 * OSS配置发布目标 仓储实现类
 *
 * @author zhouxinlei
 * @see OssPublicationTargetRepository
 * @since 2026-10-06 15:28:24
 */
@Repository
public class OssPublicationTargetRepositoryImpl
        extends ServiceImpl<OssPublicationTargetMapper, OssPublicationTarget>
        implements OssPublicationTargetRepository {
}
