package com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.User;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.ExplicitTenantUser;

/**
 * 使用显式可信租户的用户持久化入口。仅供固定主体恢复、凭据校验和认证查找使用。
 * 所有业务入口必须添加 tenant 条件；不依赖匿名请求的租户 ThreadLocal。
 * 逻辑删除由 BaseMapper 根据 @TableLogic 和全局 db-config 自动生成。
 * @author zhouxinlei
 * @since 2026-10-23
 */
@Mapper
@InterceptorIgnore(tenantLine = "true")
public interface ExplicitTenantUserMapper extends BaseMapper<ExplicitTenantUser> {

    /**
     * 查询可用于固定主体恢复的启用用户。
     *
     * @param tenantId  显式可信租户 ID
     * @param subjectId 内部主体 ID
     * @return 启用用户；主体不存在、已删除或停用时返回 {@code null}
     */
    default User selectActiveRecoverySubject(String tenantId, Long subjectId) {
        return selectOne(new QueryWrapper<ExplicitTenantUser>().select("*").lambda()
                .eq(User::getTenantId, tenantId).eq(User::getId, subjectId).eq(User::getStatus, true));
    }

    /**
     * 查询当前凭据世代。
     *
     * @param tenantId  显式可信租户 ID
     * @param subjectId 内部主体 ID
     * @return 凭据世代；启用且未删除的主体不存在时返回 {@code null}
     */
    default Long selectCurrentCredentialGeneration(String tenantId, Long subjectId) {
        User row = selectOne(new QueryWrapper<ExplicitTenantUser>().lambda().select(User::getCredentialGeneration)
                .eq(User::getTenantId, tenantId).eq(User::getId, subjectId).eq(User::getStatus, true));
        return row == null ? null : row.getCredentialGeneration();
    }

    /**
     * 按乐观锁和凭据世代条件更新恢复密码。
     *
     * @param expected        更新前读取的主体快照
     * @param encodedPassword 新密码摘要
     * @return 实际影响行数；返回 0 表示主体、版本、启用状态或凭据世代不匹配
     */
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

    /**
     * 按显式可信租户和用户名查找启用用户。
     *
     * @param tenantId 显式可信租户 ID
     * @param username 用户名
     * @return 启用用户；主体不存在、已删除或停用时返回 {@code null}
     */
    default User selectByTenantIdAndUsername(String tenantId, String username) {
        return selectOne(new QueryWrapper<ExplicitTenantUser>().select("*").lambda()
                .eq(User::getTenantId, tenantId).eq(User::getUsername, username).eq(User::getStatus, true));
    }

    /**
     * 按显式可信租户读取凭据校验主体，包含停用账号但不包含逻辑删除用户。
     *
     * <p>调用方必须先完成密码校验，再根据 {@code status} 决定是否暴露账号停用状态。</p>
     *
     * @param tenantId 显式可信租户 ID
     * @param username 用户名
     * @return 凭据校验主体；用户不存在或已删除时返回 {@code null}
     */
    default User selectCredentialVerificationSubject(String tenantId, String username) {
        return selectOne(new QueryWrapper<ExplicitTenantUser>().select("*").lambda()
                .eq(User::getTenantId, tenantId).eq(User::getUsername, username));
    }

    /**
     * 按可信租户集合统计未删除用户。
     *
     * @param tenantIds 可信租户 ID 集合
     * @return 每个有用户的租户一条统计结果；空集合返回空列表，统计包含停用用户
     */
    default java.util.List<com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.TenantUser>
            countByTenantIdList(java.util.List<String> tenantIds) {
        if (tenantIds == null || tenantIds.isEmpty()) {
            return java.util.Collections.emptyList();
        }
        java.util.List<java.util.Map<String,Object>> rows = selectMaps(
                new QueryWrapper<ExplicitTenantUser>().select("tenant_id", "COUNT(id) AS user_count")
                        .in("tenant_id", tenantIds).groupBy("tenant_id"));
        java.util.List<com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.TenantUser> result = new java.util.ArrayList<>();
        for (java.util.Map<String,Object> row : rows) {
            com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.TenantUser value =
                    new com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.TenantUser();
            value.setTenantId((String) row.get("tenant_id"));
            value.setUserCount(Math.toIntExact(((Number) row.get("user_count")).longValue()));
            result.add(value);
        }
        return result;
    }

}
