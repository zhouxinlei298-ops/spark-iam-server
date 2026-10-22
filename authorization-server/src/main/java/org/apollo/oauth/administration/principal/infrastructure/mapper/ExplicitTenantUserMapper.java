package org.apollo.oauth.administration.principal.infrastructure.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apollo.oauth.administration.principal.infrastructure.entity.User;
import org.apollo.oauth.administration.principal.infrastructure.entity.ExplicitTenantUser;

/**
 * 使用显式可信租户的用户持久化入口。仅供固定主体恢复、凭据校验和认证查找使用。
 * 所有业务入口必须添加 tenant 条件；不依赖匿名请求的租户 ThreadLocal。
 * 逻辑删除由 BaseMapper 根据 @TableLogic 和全局 db-config 自动生成。
 */
@Mapper
@InterceptorIgnore(tenantLine = "true")
public interface ExplicitTenantUserMapper extends BaseMapper<ExplicitTenantUser> {

    /** 固定租户和内部主体；SELECT * 兼容历史用户表字段，不另维护投影列清单。 */
    default User selectActiveRecoverySubject(String tenantId, Long subjectId) {
        return selectOne(new QueryWrapper<ExplicitTenantUser>().select("*").lambda()
                .eq(User::getTenantId, tenantId).eq(User::getId, subjectId).eq(User::getStatus, true));
    }

    /** 凭据世代仅由启用、未删除的同租户主体提供。 */
    default Long selectCurrentCredentialGeneration(String tenantId, Long subjectId) {
        User row = selectOne(new QueryWrapper<ExplicitTenantUser>().lambda().select(User::getCredentialGeneration)
                .eq(User::getTenantId, tenantId).eq(User::getId, subjectId).eq(User::getStatus, true));
        return row == null ? null : row.getCredentialGeneration();
    }

    /** 自定义 CAS 条件保留；删除过滤由框架生成，凭据世代与密码原子递增。 */
    default int updateRecoveryPassword(User expected, String encodedPassword) {
        LambdaUpdateWrapper<ExplicitTenantUser> update = new LambdaUpdateWrapper<>();
        update.eq(User::getTenantId, expected.getTenantId()).eq(User::getId, expected.getId())
                .eq(User::getVersion, expected.getVersion()).eq(User::getEmailVerified, true)
                .eq(User::getStatus, true).gt(User::getCredentialGeneration, 0L)
                .lt(User::getCredentialGeneration, Long.MAX_VALUE)
                .set(User::getPassword, encodedPassword)
                .setSql("version = version + 1, credential_generation = credential_generation + 1");
        // Wrapper-only 更新显式表达版本 CAS；不交给实体 @Version 再次递增。
        return update(null, update);
    }

    /** 按显式可信租户查找启用用户，删除过滤由框架生成。 */
    default User selectByTenantIdAndUsername(String tenantId, String username) {
        return selectOne(new QueryWrapper<ExplicitTenantUser>().select("*").lambda()
                .eq(User::getTenantId, tenantId).eq(User::getUsername, username).eq(User::getStatus, true));
    }

    /**
     * 按显式可信租户读取凭据校验主体，包含停用账号但不包含逻辑删除用户。
     *
     * <p>调用方必须先完成密码校验，再根据 {@code status} 决定是否暴露账号停用状态。</p>
     */
    default User selectCredentialVerificationSubject(String tenantId, String username) {
        return selectOne(new QueryWrapper<ExplicitTenantUser>().select("*").lambda()
                .eq(User::getTenantId, tenantId).eq(User::getUsername, username));
    }

    /** 按可信租户集合统计未删除用户，包含停用用户；空集合不执行查询。 */
    default java.util.List<org.apollo.oauth.administration.principal.infrastructure.entity.TenantUser>
            countByTenantIdList(java.util.List<String> tenantIds) {
        if (tenantIds == null || tenantIds.isEmpty()) {
            return java.util.Collections.emptyList();
        }
        java.util.List<java.util.Map<String,Object>> rows = selectMaps(
                new QueryWrapper<ExplicitTenantUser>().select("tenant_id", "COUNT(id) AS user_count")
                        .in("tenant_id", tenantIds).groupBy("tenant_id"));
        java.util.List<org.apollo.oauth.administration.principal.infrastructure.entity.TenantUser> result = new java.util.ArrayList<>();
        for (java.util.Map<String,Object> row : rows) {
            org.apollo.oauth.administration.principal.infrastructure.entity.TenantUser value =
                    new org.apollo.oauth.administration.principal.infrastructure.entity.TenantUser();
            value.setTenantId((String) row.get("tenant_id"));
            value.setUserCount(Math.toIntExact(((Number) row.get("user_count")).longValue()));
            result.add(value);
        }
        return result;
    }

}
