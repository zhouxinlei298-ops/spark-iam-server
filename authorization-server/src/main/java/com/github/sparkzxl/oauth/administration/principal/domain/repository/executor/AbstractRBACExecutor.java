package com.github.sparkzxl.oauth.administration.principal.domain.repository.executor;

import com.github.sparkzxl.cache.service.CacheService;
import com.github.sparkzxl.core.entity.cache.CacheKey;
import com.github.sparkzxl.core.thread.ThreadPoolExecutorFactory;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.function.Function;
import org.apache.commons.collections4.CollectionUtils;
import com.github.sparkzxl.oauth.administration.principal.application.model.RBACDTO;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.RBACData;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserVO;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.User;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.UserRoleRelation;
import com.github.sparkzxl.oauth.administration.shared.domain.model.bo.OrganizationInfo;
import com.github.sparkzxl.oauth.administration.shared.domain.model.bo.RoleInfo;
import com.github.sparkzxl.oauth.administration.shared.domain.model.bo.StationInfo;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.cache.RbacDataCacheKeyBuilder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 抽象父类RBAC基本模型执行器
 *
 * @author zhouxinlei
 * @since 2025-02-24 14:41:21
 */
@Component
public abstract class AbstractRBACExecutor implements IRBACExecutor {

    private static final RbacDataCacheKeyBuilder RBAC_DATA_CACHE_KEY_BUILDER = new RbacDataCacheKeyBuilder();

    @Autowired
    private CacheService cacheService;

    protected final ExecutorService rbacExecutorService = ThreadPoolExecutorFactory.getThreadPoolExecutor(
            2,
            4,
            5,
            50, "rbac-thread-pool", new ThreadPoolExecutor.CallerRunsPolicy());

    /**
     * {@inheritDoc}
     */
    @Override
    public RBACData getRbacData(UserVO user) {
        CacheKey rbacCacheKey = rbacCacheKey(user.getId(), user.getUserType());
        Function<UserVO, RBACData> function = (userVo) -> queryRbacData(userVo.getId(), userVo.getUserType(), userVo.getOrganizationId());
        return cacheService.get(rbacCacheKey, key -> function.apply(user));
    }


    /**
     * {@inheritDoc}
     */
    @Override
    public RBACData getRbacData(User user) {
        CacheKey rbacCacheKey = rbacCacheKey(user.getId(), user.getUserType());
        Function<User, RBACData> function = (userVo) -> queryRbacData(userVo.getId(), userVo.getUserType(), userVo.getOrganizationId());
        return cacheService.get(rbacCacheKey, key -> function.apply(user));
    }

    /**
     * 查询RBAC数据
     *
     * @param id             用户Id
     * @param userType       用户类型
     * @param organizationId 组织Id
     * @return RBACData
     */
    public abstract RBACData queryRbacData(Long id, String userType, Long organizationId);

    /**
     * 生成 RBAC 数据缓存键。
     *
     * @param userId   用户Id
     * @param userType 用户类型
     * @return String
     */
    protected CacheKey rbacCacheKey(Long userId, String userType) {
        return RBAC_DATA_CACHE_KEY_BUILDER.key(userId, userType);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void saveRbacData(User user, RBACDTO rbacDto) {
        handleSaveRbacData(user, rbacDto);
        cacheService.del(rbacCacheKey(user.getId(), user.getUserType()));
    }

    /**
     * 处理保存RBAC数据
     *
     * @param user    用户信息
     * @param rbacDto 权限模型保存信息
     */
    abstract void handleSaveRbacData(User user, RBACDTO rbacDto);


    protected void buildUserRoleRelation(List<UserRoleRelation> relationList, Long userId, Long organizationId, List<Long> ids, String relationType) {
        if (CollectionUtils.isEmpty(ids)) {
            return;
        }
        for (Long id : ids) {
            UserRoleRelation relation = new UserRoleRelation();
            relation.setUserId(userId);
            relation.setOrganizationId(organizationId);
            relation.setRelationType(relationType);
            relation.setRelationId(id.toString());
            relationList.add(relation);
        }
    }

    protected void stripAuditFields(OrganizationInfo organizationInfo) {
        if (organizationInfo != null) {
            organizationInfo.setCreatedAt(null);
            organizationInfo.setCreatedBy(null);
        }
    }

    protected void stripAuditFields(RoleInfo roleInfo) {
        if (roleInfo != null) {
            roleInfo.setCreatedAt(null);
            roleInfo.setCreatedBy(null);
        }
    }

    protected void stripAuditFields(StationInfo stationInfo) {
        if (stationInfo != null) {
            stationInfo.setCreatedAt(null);
            stationInfo.setCreatedBy(null);
        }
    }
}
