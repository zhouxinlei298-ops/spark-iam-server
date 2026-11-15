package com.github.sparkzxl.oauth.administration.platform.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.DatasourceConfigRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.DatasourceConfig;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.DatasourceConfigMapper;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 数据源配置 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2025-04-10
 */
@Repository
public class DatasourceConfigRepositoryImpl extends ServiceImpl<DatasourceConfigMapper, DatasourceConfig> implements DatasourceConfigRepository {


    /**
     * {@inheritDoc}
     */
    @Override
    public DatasourceConfig getByCode(String code) {
        return baseMapper.selectOne(new LambdaQueryWrapper<DatasourceConfig>()
                .eq(DatasourceConfig::getCode, code));
    }
}
