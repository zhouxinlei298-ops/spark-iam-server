package com.github.sparkzxl.oauth.administration.principal.infrastructure.repository;

import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.TenantBootstrapTemplate;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.TenantBootstrapTemplateMapper;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.TenantBootstrapTemplateRepository;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 租户初始化模板：新租户聚合初始化契约的平台级数据化存储 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-11-22 13:29:14
 */
@Repository
public class TenantBootstrapTemplateRepositoryImpl extends ServiceImpl<TenantBootstrapTemplateMapper, TenantBootstrapTemplate> implements TenantBootstrapTemplateRepository {

    /**
     * {@inheritDoc}
     */
    @Override
    public TenantBootstrapTemplate findActiveByCode(String templateCode) {
        return getOne(new LambdaQueryWrapper<TenantBootstrapTemplate>()
                .eq(TenantBootstrapTemplate::getTemplateCode, templateCode)
                .eq(TenantBootstrapTemplate::getStatus, Boolean.TRUE)
                .last("LIMIT 1"), false);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public TenantBootstrapTemplate findByCode(String templateCode) {
        return getOne(new LambdaQueryWrapper<TenantBootstrapTemplate>()
                .eq(TenantBootstrapTemplate::getTemplateCode, templateCode)
                .last("LIMIT 1"), false);
    }
}
