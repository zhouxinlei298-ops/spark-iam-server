package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.github.sparkzxl.cache.redis.RedisOps;
import java.util.*;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.sharedkernel.oauth.CacheKeyDefinition;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * 租户注销时的业务缓存清理。
 *
 * <p>业务缓存 key 形如 {@code 前缀:租户:主键}，租户段取自写入时的请求上下文。租户注销后如果再次
 * 创建同名租户，旧缓存会被重新命中，因此注销前必须清空该租户的全部业务缓存。少量缓存的 key 不带
 * 租户段（应用 appId、应用 MFA 场景、RBAC 数据、附件），按本租户当前持有的标识逐个清理。</p>
 *
 * @author zhouxinlei
 * @since 2026-09-12
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TenantCacheEvictionService {

    /**
     * key 中第二段就是租户标识的缓存前缀。
     *
     * <p>保持与 {@code CacheKeyBuilder#getKey} 的拼接顺序一致：{@code 前缀:租户:后缀}。</p>
     */
    private static final List<String> TENANT_SCOPED_PREFIXES = Collections.unmodifiableList(Arrays.asList(
            CacheKeyDefinition.USER,
            CacheKeyDefinition.USER_CODE,
            CacheKeyDefinition.ROLE,
            CacheKeyDefinition.ORGANIZATION,
            CacheKeyDefinition.STATION,
            CacheKeyDefinition.MENU,
            CacheKeyDefinition.ENTERPRISE,
            CacheKeyDefinition.APPLICATION_SCOPE_APP_ID,
            CacheKeyDefinition.TENANT_PASSKEY_RP_CONFIG,
            CacheKeyDefinition.TENANT_INTERACTION_FRONTEND,
            CacheKeyDefinition.TENANT_INFO_DETAIL,
            CacheKeyDefinition.TENANT_LOGIN_POLICY_ACTIVE,
            CacheKeyDefinition.TENANT_AUTH_PAGE_PROFILE));

    private static final String TENANT_APPLICATION_IDS_SQL =
            "SELECT app_id FROM sys_application WHERE tenant_id = ?";
    private static final String TENANT_USER_IDS_SQL = "SELECT id FROM sys_users WHERE tenant_id = ?";
    private static final String TENANT_OSS_UPLOAD_RECORD_IDS_SQL =
            "SELECT id FROM sys_oss_upload_record WHERE tenant_id = ?";

    private final JdbcTemplate jdbcTemplate;
    private final RedisOps redisOps;

    /**
     * 清理租户的全部业务缓存。
     *
     * <p>必须在删除租户数据之前调用：不带租户段的缓存需要先读取本租户当前持有的应用、用户和
     * 附件标识。清理失败会抛出异常，由调用方的租户注销事务回滚，避免出现"数据已删、缓存还在"。</p>
     *
     * @param tenantId 租户标识
     */
    public void evictTenantCaches(String tenantId) {
        for (String prefix : TENANT_SCOPED_PREFIXES) {
            redisOps.scanUnlink(prefix + ":" + tenantId + ":*");
        }
        redisOps.scanUnlink(CacheKeyDefinition.ENTERPRISE_LIST_CACHE_ALL + ":" + tenantId);

        evictKeysOwnedBy(CacheKeyDefinition.APPLICATION_APP_ID, tenantOwnedStringIds(tenantId));
        evictKeysOwnedBy(CacheKeyDefinition.APPLICATION_CLIENT_PROTOCOL, tenantOwnedStringIds(tenantId));
        evictKeysOwnedBy(CacheKeyDefinition.APPLICATION_CLIENT_POLICY_PROTOCOL, tenantOwnedStringIds(tenantId));
        evictKeysOwnedBy(CacheKeyDefinition.APPLICATION_MFA_APP_SCENE, tenantOwnedStringIds(tenantId));
        evictKeysOwnedBy(CacheKeyDefinition.RBAC_DATA, tenantOwnedLongIds(TENANT_USER_IDS_SQL, tenantId));
        evictKeysOwnedBy(CacheKeyDefinition.OSS_UPLOAD_RECORD,
                tenantOwnedLongIds(TENANT_OSS_UPLOAD_RECORD_IDS_SQL, tenantId));
    }

    private Set<String> tenantOwnedStringIds(String tenantId) {
        return jdbcTemplate.queryForList(TENANT_APPLICATION_IDS_SQL, String.class, tenantId).stream()
                .filter(StringUtils::isNotBlank)
                .collect(Collectors.toSet());
    }

    private Set<String> tenantOwnedLongIds(String sql, String tenantId) {
        return jdbcTemplate.queryForList(sql, Long.class, tenantId).stream()
                .filter(Objects::nonNull)
                .map(String::valueOf)
                .collect(Collectors.toSet());
    }

    /**
     * 清理指定前缀下归属于给定标识集合的缓存。
     *
     * <p>这些 key 不带租户段，例如 {@code application_app_id:{APP_ID}}、
     * {@code user:rbac-data:{USER_ID}:{USER_TYPE}}，只能按本租户持有的标识过滤后再删除。</p>
     *
     * @param prefix   缓存前缀
     * @param ownedIds 本租户持有的标识集合
     */
    private void evictKeysOwnedBy(String prefix, Set<String> ownedIds) {
        if (ownedIds.isEmpty()) {
            return;
        }
        List<String> scannedKeys = redisOps.scan(prefix + ":*");
        if (CollectionUtils.isEmpty(scannedKeys)) {
            return;
        }
        List<String> ownedKeys = new ArrayList<>();
        for (String key : scannedKeys) {
            if (key != null && ownedIds.contains(keyOwner(key, prefix))) {
                ownedKeys.add(key);
            }
        }
        if (ownedKeys.isEmpty()) {
            return;
        }
        redisOps.unlinkStrs(ownedKeys);
        log.info("tenant cache evicted: prefix={}, keys={}", prefix, ownedKeys.size());
    }

    /**
     * 取 {@code 前缀:归属标识[:后缀]} 中紧跟前缀的归属标识。
     *
     * @param key    缓存 key
     * @param prefix 缓存前缀
     * @return 归属标识，key 与前缀不匹配时返回空串
     */
    private static String keyOwner(String key, String prefix) {
        if (!key.startsWith(prefix + ":")) {
            return "";
        }
        String remainder = key.substring(prefix.length() + 1);
        int separator = remainder.indexOf(':');
        return separator < 0 ? remainder : remainder.substring(0, separator);
    }
}
