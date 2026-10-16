package org.apollo.oauth.administration.identity.infrastructure.repository;

import cn.hutool.core.convert.Convert;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.github.sparkzxl.core.entity.cache.CacheKey;
import com.github.sparkzxl.core.entity.cache.CacheKeyBuilder;
import com.github.sparkzxl.mybatis.base.service.impl.SuperCacheServiceImpl;
import com.google.common.collect.Maps;
import java.io.Serializable;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.apache.commons.collections4.CollectionUtils;
import org.apollo.oauth.administration.identity.domain.repository.UserRepository;
import org.apollo.oauth.administration.identity.infrastructure.entity.User;
import org.apollo.oauth.administration.identity.infrastructure.mapper.UserMapper;
import org.apollo.oauth.administration.organization.infrastructure.entity.TenantUser;
import org.apollo.oauth.administration.protection.domain.model.ProtectedFieldCode;
import org.apollo.oauth.administration.shared.domain.constant.enums.RBACModelEnum;
import org.apollo.oauth.administration.shared.infrastructure.cache.UserCacheKeyBuilder;
import org.apollo.oauth.administration.shared.infrastructure.cache.UserCodeCacheKeyBuilder;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 用户信息 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
@Repository
public class UserRepositoryImpl extends SuperCacheServiceImpl<UserMapper, User> implements UserRepository {

    /** {@inheritDoc} */
    @Override
    public boolean updateProfile(User user, Map<String, String> contactUpdates) {
        LambdaUpdateWrapper<User> update = new LambdaUpdateWrapper<>();
        update.eq(User::getId, user.getId());
        update.eq(User::getVersion, user.getVersion());
        update.set(User::getUserType, user.getUserType());
        update.set(User::getRbacModel, user.getRbacModel());
        update.set(User::getUsername, user.getUsername());
        update.set(User::getName, user.getName());
        update.set(User::getNickname, user.getNickname());
        update.set(contactUpdates.containsKey(ProtectedFieldCode.USER_EMAIL), User::getEmail,
                contactUpdates.get(ProtectedFieldCode.USER_EMAIL));
        update.set(User::getBirthdate, user.getBirthdate());
        update.set(User::getGender, user.getGender());
        update.set(contactUpdates.containsKey(ProtectedFieldCode.USER_PHONE), User::getPhoneNumber,
                contactUpdates.get(ProtectedFieldCode.USER_PHONE));
        update.set(User::getAddress, user.getAddress());
        update.set(User::getAvatar, user.getAvatar());
        update.set(User::getStatus, user.getStatus());
        update.set(User::getOrganizationId, user.getOrganizationId());
        update.set(User::getVersion, user.getVersion() + 1);
        update.set(user.getPositionStatus() != null, User::getPositionStatus, user.getPositionStatus());
        return update(update);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public User getByTenantIdAndUsername(String tenantId, String username) {
        if (tenantId == null || tenantId.trim().isEmpty()
                || username == null || username.trim().isEmpty()) {
            return null;
        }
        return baseMapper.selectByTenantIdAndUsername(tenantId.trim(), username.trim());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public User getByCode(String code) {
        CacheKey cacheKey = new UserCodeCacheKeyBuilder().key(code);
        Function<CacheKey, Object> loader = k -> getObj(new LambdaQueryWrapper<User>()
                .select(User::getId).eq(User::getUserCode, code), Convert::toLong);
        return getByKey(cacheKey, loader);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public long countByTenantIdAndUsername(String tenantId, String username) {
        if (tenantId == null || tenantId.trim().isEmpty()
                || username == null || username.trim().isEmpty()) {
            return 0L;
        }
        return baseMapper.countByTenantIdAndUsername(tenantId.trim(), username.trim());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Integer> listByTenantIdList(List<String> tenantIdList) {
        if (CollectionUtils.isEmpty(tenantIdList)) {
            return Maps.newHashMap();
        }
        List<TenantUser> tenantUsers = baseMapper.countByTenantIdList(tenantIdList);
        return tenantUsers.stream().collect(Collectors.toMap(TenantUser::getTenantId, TenantUser::getUserCount));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean removeById(Serializable id) {
        User user = getById(id);
        boolean removed = super.removeById(id);
        delCache(new UserCodeCacheKeyBuilder().key(user.getUserCode()));
        return removed;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean removeByIds(Collection<?> idList) {
        List<User> users = baseMapper.selectList(new LambdaQueryWrapper<User>().in(User::getId, idList));
        boolean removed = super.removeByIds(idList);
        for (User user : users) {
            delCache(new UserCodeCacheKeyBuilder().key(user.getUserCode()));
        }
        return removed;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<User> listByOrganizationIdList(List<Long> organizationIdList) {
        if (CollectionUtils.isEmpty(organizationIdList)) {
            return Collections.emptyList();
        }
        return baseMapper.selectList(new LambdaQueryWrapper<User>()
                .eq(User::getRbacModel, RBACModelEnum.RBAC0.getCode())
                .in(User::getOrganizationId, organizationIdList));
    }

    @Override
    protected CacheKeyBuilder cacheKeyBuilder() {
        return new UserCacheKeyBuilder();
    }
}
