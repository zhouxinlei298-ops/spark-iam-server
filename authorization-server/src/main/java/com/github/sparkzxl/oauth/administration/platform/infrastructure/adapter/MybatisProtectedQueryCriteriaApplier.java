package com.github.sparkzxl.oauth.administration.platform.infrastructure.adapter;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import java.util.Map;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.shared.application.port.CurrentTenantProvider;
import com.github.sparkzxl.protection.sdk.exception.ProtectedWriteException;
import com.github.sparkzxl.protection.sdk.spring.ProtectedQueryCriteria;
import com.github.sparkzxl.protection.sdk.spring.ProtectedQueryCriteriaApplier;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;

/**
 * <p>
 * MyBatis 受保护精确查询条件适配器
 * </p>
 *
 * <p>将 SDK 已准备的 {@code protectionFieldCode -> eq_idx} 条件绑定到当前 QueryWrapper，
 * 仅通过受保护字段投影查询主体 ID。{@code protectionFieldCode} 用于投影字段和精确检索；
 * {@code attributeFieldCode} 仅用于动态属性记录的物理字段定位，二者不能互换。</p>
 *
 * <p>明文只允许在 SDK 切面生成 eq_idx 的同步调用期内存在，密文和掩码都不能进入 QueryWrapper。
 * 本适配器不创建或传播事务，主表查询与投影子查询由调用方的本地数据库连接一致执行；租户缺失、
 * 主体不匹配或条件格式错误时 fail-closed 并拒绝查询，避免回退为业务密文字段的明文匹配。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-13 00:00:00
 */
@Component
@RequiredArgsConstructor
public class MybatisProtectedQueryCriteriaApplier implements ProtectedQueryCriteriaApplier<QueryWrapper<?>> {

    private final CurrentTenantProvider currentTenantProvider;

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean supports(String ownerType, QueryWrapper<?> queryTarget) {
        return StringUtils.isNotBlank(ownerType) && queryTarget != null;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void apply(String ownerType, QueryWrapper<?> queryWrapper, ProtectedQueryCriteria criteria) {
        if (!supports(ownerType, queryWrapper) || criteria == null) {
            throw new ProtectedWriteException("protected query target is invalid");
        }
        if (criteria.isEmpty()) {
            return;
        }
        String tenantId = currentTenantProvider.currentTenantId();
        if (StringUtils.isBlank(tenantId)) {
            throw new ProtectedWriteException("protected exact query requires a tenant context");
        }
        for (Map.Entry<String, String> entry : criteria.getExactIndexes().entrySet()) {
            String[] key = entry.getKey().split(":", 2);
            if (key.length != 2 || !ownerType.equals(key[0]) || StringUtils.isBlank(entry.getValue())) {
                throw new ProtectedWriteException("protected query condition does not match query owner type");
            }
            // 只绑定 eq_idx 参数，禁止以明文拼接或匹配业务密文字段。
            queryWrapper.apply("id IN (SELECT owner_id FROM sys_protected_field_value "
                            + "WHERE tenant_id = {0} AND owner_type = {1} AND field_code = {2} AND eq_idx = {3})",
                    tenantId, key[0], key[1], entry.getValue());
        }
        com.github.sparkzxl.protection.sdk.spring.ProtectedQueryCriteriaHolder.markApplied();
    }
}
