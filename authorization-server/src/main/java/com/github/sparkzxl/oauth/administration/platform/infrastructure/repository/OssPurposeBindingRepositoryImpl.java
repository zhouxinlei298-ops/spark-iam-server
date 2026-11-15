package com.github.sparkzxl.oauth.administration.platform.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.OssPurposeBindingRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.OssPurposeBinding;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.OssPurposeBindingMapper;
import org.springframework.stereotype.Repository;

/**
 * OSS用途绑定 仓储实现类
 *
 * @author zhouxinlei
 * @see OssPurposeBindingRepository
 * @since 2026-10-06 15:28:24
 */
@Repository
public class OssPurposeBindingRepositoryImpl
        extends ServiceImpl<OssPurposeBindingMapper, OssPurposeBinding>
        implements OssPurposeBindingRepository {
}
