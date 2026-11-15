package com.github.sparkzxl.oauth.administration.platform.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.OssPublicationConfigRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.OssPublicationConfig;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.OssPublicationConfigMapper;
import org.springframework.stereotype.Repository;

/**
 * OSS发布目标配置挂载 仓储实现类
 *
 * @author zhouxinlei
 * @see OssPublicationConfigRepository
 * @since 2026-10-06 22:02:58
 */
@Repository
public class OssPublicationConfigRepositoryImpl
        extends ServiceImpl<OssPublicationConfigMapper, OssPublicationConfig>
        implements OssPublicationConfigRepository {
}
