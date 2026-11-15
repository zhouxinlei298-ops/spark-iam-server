package com.github.sparkzxl.oauth.administration.authentication.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantAuthPageAssetRepository;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantAuthPageAsset;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.mapper.TenantAuthPageAssetMapper;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 租户认证页受控资产 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-30 19:47:47
 */
@Repository
public class TenantAuthPageAssetRepositoryImpl extends ServiceImpl<TenantAuthPageAssetMapper, TenantAuthPageAsset> implements TenantAuthPageAssetRepository {

}
