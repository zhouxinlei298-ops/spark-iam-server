package org.apollo.oauth.administration.platform.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.apollo.oauth.administration.platform.domain.repository.OssStorageConfigRepository;
import org.apollo.oauth.administration.platform.infrastructure.entity.OssStorageConfig;
import org.apollo.oauth.administration.platform.infrastructure.mapper.OssStorageConfigMapper;
import org.springframework.stereotype.Repository;

/**
 * OSS存储配置 仓储实现类
 *
 * @author zhouxinlei
 * @see OssStorageConfigRepository
 * @since 2026-10-06 15:28:24
 */
@Repository
public class OssStorageConfigRepositoryImpl
        extends ServiceImpl<OssStorageConfigMapper, OssStorageConfig>
        implements OssStorageConfigRepository {
}
