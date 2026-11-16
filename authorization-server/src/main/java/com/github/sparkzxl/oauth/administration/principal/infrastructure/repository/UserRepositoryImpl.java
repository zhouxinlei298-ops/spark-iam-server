package com.github.sparkzxl.oauth.administration.principal.infrastructure.repository;

import cn.hutool.core.convert.Convert;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.github.sparkzxl.core.entity.cache.CacheKey;
import com.github.sparkzxl.core.entity.cache.CacheKeyBuilder;
import com.github.sparkzxl.mybatis.base.service.impl.SuperCacheServiceImpl;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.google.common.collect.Maps;
import java.io.Serializable;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.apache.commons.collections4.CollectionUtils;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.UserRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.query.RbacDataCriteria;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.User;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.ExplicitTenantUserMapper;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.UserMapper;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.TenantUser;
import com.github.sparkzxl.oauth.administration.platform.domain.model.ProtectedFieldCode;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.RBACModelEnum;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.cache.UserCacheKeyBuilder;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.cache.UserCodeCacheKeyBuilder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * <p>
 * 用户信息 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 * @see UserRepository
 * @see UserMapper
 * @see RbacDataCriteria
 */
@Repository
public class UserRepositoryImpl extends SuperCacheServiceImpl<UserMapper, User> implements UserRepository {

    @Autowired
    private ExplicitTenantUserMapper explicitTenantUserMapper;

    /**
     * 按 RBAC 结构化条件分页查询用户。
     *
     * <p>RBAC 条件由 {@link UserMapper#selectRbacPage} 对应的 XML 统一维护，租户 ID 必须由应用层校验后传入。</p>
     *
     * @param page          分页参数
     * @param queryWrapper  基础用户与保护字段条件
     * @param rbacDataQuery RBAC 结构化查询条件
     * @param tenantId      已校验的当前租户 ID
     * @return 用户分页结果
     */
    @Override
    public Page<User> pageByRbac(Page<User> page, QueryWrapper<User> queryWrapper,
                                 RbacDataCriteria rbacDataQuery, String tenantId) {
        return baseMapper.selectRbacPage(page, queryWrapper, rbacDataQuery, tenantId);
    }

    @Override
    public User getByIdIgnoreTenant(Long id) {
        return id == null ? null : baseMapper.selectByIdIgnoreTenant(id);
    }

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
        // 手机验证标志只在管理端显式变更联系方式时由应用层置定值（false）；平时为 null 不落 SET，维持原值。
        update.set(user.getPhoneNumberVerified() != null, User::getPhoneNumberVerified, user.getPhoneNumberVerified());
        return update(update);
    }

    /** {@inheritDoc} */
    @Override
    public User getActiveRecoverySubject(String tenantId, Long subjectId) {
        if (tenantId == null || tenantId.trim().isEmpty() || subjectId == null) {
            return null;
        }
        return explicitTenantUserMapper.selectActiveRecoverySubject(tenantId, subjectId);
    }

    /** {@inheritDoc} */
    @Override
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public boolean updateRecoveryPassword(User expected, String encodedPassword) {
        if (!TransactionSynchronizationManager.isActualTransactionActive()
                || TransactionSynchronizationManager.isCurrentTransactionReadOnly()) {
            throw new IllegalStateException("recovery password update requires a writable business transaction");
        }
        if (expected == null || expected.getId() == null || expected.getVersion() == null
                || expected.getTenantId() == null || expected.getTenantId().trim().isEmpty()
                || !Boolean.TRUE.equals(expected.getEmailVerified()) || expected.getEmail() == null
                || encodedPassword == null || encodedPassword.isEmpty()) {
            return false;
        }
        // Redis 负责流程准入；Java 严格核对可信快照，UPDATE 的原版本条件拒绝读取后的并发变更。
        User current = explicitTenantUserMapper.selectActiveRecoverySubject(expected.getTenantId(), expected.getId());
        if (current == null || !expected.getVersion().equals(current.getVersion())
                || !expected.getEmail().equals(current.getEmail()) || !Boolean.TRUE.equals(current.getEmailVerified())) {
            return false;
        }
        return explicitTenantUserMapper.updateRecoveryPassword(expected, encodedPassword) == 1;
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
        return explicitTenantUserMapper.selectByTenantIdAndUsername(tenantId.trim(), username.trim());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public User getCredentialVerificationSubject(String tenantId, String username) {
        if (tenantId == null || tenantId.trim().isEmpty()
                || username == null || username.trim().isEmpty()) {
            return null;
        }
        return explicitTenantUserMapper.selectCredentialVerificationSubject(tenantId.trim(), username.trim());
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
        List<TenantUser> tenantUsers = explicitTenantUserMapper.countByTenantIdList(tenantIdList);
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
