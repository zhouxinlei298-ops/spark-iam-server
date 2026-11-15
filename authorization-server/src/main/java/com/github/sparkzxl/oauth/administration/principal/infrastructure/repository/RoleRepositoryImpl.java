package com.github.sparkzxl.oauth.administration.principal.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.github.sparkzxl.core.entity.cache.CacheKeyBuilder;
import com.github.sparkzxl.mybatis.base.service.impl.SuperCacheServiceImpl;
import java.util.Collections;
import java.util.List;
import org.apache.commons.collections4.CollectionUtils;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.RoleRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Role;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.RoleMapper;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.cache.RoleCacheKeyBuilder;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 角色信息 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
@Repository
public class RoleRepositoryImpl extends SuperCacheServiceImpl<RoleMapper, Role> implements RoleRepository {

    /**
     * {@inheritDoc}
     */
    @Override
    public List<Role> listByRoleCodeList(List<String> roleCodes) {
        if (CollectionUtils.isEmpty(roleCodes)) {
            return Collections.emptyList();
        }
        return baseMapper.selectList(new LambdaQueryWrapper<Role>().in(Role::getCode, roleCodes));
    }

    @Override
    protected CacheKeyBuilder cacheKeyBuilder() {
        return new RoleCacheKeyBuilder();
    }
}
