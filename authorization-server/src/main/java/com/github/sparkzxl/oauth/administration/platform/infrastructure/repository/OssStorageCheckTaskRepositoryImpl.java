package com.github.sparkzxl.oauth.administration.platform.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.OssStorageCheckTaskRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.OssStorageCheckTask;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.OssStorageCheckTaskMapper;
import org.springframework.stereotype.Repository;

/**
 * OSS存储检查任务 仓储实现类
 *
 * @author zhouxinlei
 * @see OssStorageCheckTaskRepository
 * @since 2026-10-06 15:28:24
 */
@Repository
public class OssStorageCheckTaskRepositoryImpl
        extends ServiceImpl<OssStorageCheckTaskMapper, OssStorageCheckTask>
        implements OssStorageCheckTaskRepository {
}
