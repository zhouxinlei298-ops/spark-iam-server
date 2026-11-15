package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.github.sparkzxl.cache.redis.RedisOps;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import com.github.sparkzxl.oauth.sharedkernel.oauth.CacheKeyDefinition;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * 租户缓存Eviction服务测试。
 *
 * @author zhouxinlei
 * @since 2026-09-12
 */
@ExtendWith(MockitoExtension.class)
class TenantCacheEvictionServiceTest {

    private static final String TENANT = "tenant-a";

    @Mock
    private JdbcTemplate jdbcTemplate;
    @Mock
    private RedisOps redisOps;

    @Test
    void evictsEveryTenantScopedCachePrefixByPattern() {
        stubOwnedIds(Collections.emptyList(), Collections.emptyList(), Collections.emptyList());

        new TenantCacheEvictionService(jdbcTemplate, redisOps).evictTenantCaches(TENANT);

        for (String prefix : Arrays.asList(CacheKeyDefinition.USER, CacheKeyDefinition.USER_CODE,
                CacheKeyDefinition.ROLE, CacheKeyDefinition.ORGANIZATION, CacheKeyDefinition.STATION,
                CacheKeyDefinition.MENU, CacheKeyDefinition.ENTERPRISE,
                CacheKeyDefinition.APPLICATION_SCOPE_APP_ID)) {
            verify(redisOps).scanUnlink(prefix + ":" + TENANT + ":*");
        }
        verify(redisOps).scanUnlink(CacheKeyDefinition.ENTERPRISE_LIST_CACHE_ALL + ":" + TENANT);
    }

    @Test
    void deletesOnlyKeysOwnedByTheTenantWhenTheKeyHasNoTenantSegment() {
        stubOwnedIds(Arrays.asList("app-1", "app-2"), Arrays.asList(11L, 12L), Collections.singletonList(21L));
        when(redisOps.scan(CacheKeyDefinition.APPLICATION_APP_ID + ":*"))
                .thenReturn(Arrays.asList(CacheKeyDefinition.APPLICATION_APP_ID + ":app-1",
                        CacheKeyDefinition.APPLICATION_APP_ID + ":app-9"));
        when(redisOps.scan(CacheKeyDefinition.APPLICATION_CLIENT_PROTOCOL + ":*"))
                .thenReturn(Collections.singletonList(
                        CacheKeyDefinition.APPLICATION_CLIENT_PROTOCOL + ":app-1"));
        when(redisOps.scan(CacheKeyDefinition.APPLICATION_CLIENT_POLICY_PROTOCOL + ":*"))
                .thenReturn(Collections.singletonList(
                        CacheKeyDefinition.APPLICATION_CLIENT_POLICY_PROTOCOL + ":app-2"));
        when(redisOps.scan(CacheKeyDefinition.APPLICATION_MFA_APP_SCENE + ":*"))
                .thenReturn(Collections.singletonList(
                        CacheKeyDefinition.APPLICATION_MFA_APP_SCENE + ":app-2:LOGIN"));
        when(redisOps.scan(CacheKeyDefinition.RBAC_DATA + ":*"))
                .thenReturn(Arrays.asList(CacheKeyDefinition.RBAC_DATA + ":11:EMPLOYEE",
                        CacheKeyDefinition.RBAC_DATA + ":99:EMPLOYEE"));
        when(redisOps.scan(CacheKeyDefinition.OSS_UPLOAD_RECORD + ":*"))
                .thenReturn(Collections.singletonList(CacheKeyDefinition.OSS_UPLOAD_RECORD + ":21"));

        new TenantCacheEvictionService(jdbcTemplate, redisOps).evictTenantCaches(TENANT);

        verify(redisOps).unlinkStrs(Collections.singletonList(CacheKeyDefinition.APPLICATION_APP_ID + ":app-1"));
        verify(redisOps).unlinkStrs(
                Collections.singletonList(CacheKeyDefinition.APPLICATION_CLIENT_PROTOCOL + ":app-1"));
        verify(redisOps).unlinkStrs(
                Collections.singletonList(CacheKeyDefinition.APPLICATION_CLIENT_POLICY_PROTOCOL + ":app-2"));
        verify(redisOps).unlinkStrs(
                Collections.singletonList(CacheKeyDefinition.APPLICATION_MFA_APP_SCENE + ":app-2:LOGIN"));
        verify(redisOps).unlinkStrs(Collections.singletonList(CacheKeyDefinition.RBAC_DATA + ":11:EMPLOYEE"));
        verify(redisOps).unlinkStrs(
                Collections.singletonList(CacheKeyDefinition.OSS_UPLOAD_RECORD + ":21"));
    }

    @Test
    void skipsOwnedKeyScanWhenTheTenantHoldsNoBusinessIdentifiers() {
        stubOwnedIds(Collections.emptyList(), Collections.emptyList(), Collections.emptyList());

        new TenantCacheEvictionService(jdbcTemplate, redisOps).evictTenantCaches(TENANT);

        verify(redisOps, never()).scan(anyString());
        verify(redisOps, never()).unlinkStrs(anyList());
    }

    private void stubOwnedIds(List<String> applicationIds, List<Long> userIds, List<Long> attachmentIds) {
        when(jdbcTemplate.queryForList(anyString(), eq(String.class), eq(TENANT))).thenReturn(applicationIds);
        when(jdbcTemplate.queryForList(anyString(), eq(Long.class), eq(TENANT)))
                .thenReturn(userIds, attachmentIds);
    }
}
