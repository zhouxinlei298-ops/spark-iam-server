package com.github.sparkzxl.oauth.administration.oauth.infrastructure.repository;

import com.github.sparkzxl.cache.service.CacheService;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClientScope;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper.ApplicationClientScopeMapper;
import com.github.sparkzxl.oauth.administration.support.CacheServiceTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 应用级 Scope 关联（协议查询）缓存测试（C3-1）。
 *
 * <p>同意策略与客户端快照在同一执行里都会读这份关联；缓存后同一 appId 只打库一次，
 * 关联写入后必须立即失效。</p>
 *
 * @author zhouxinlei
 * @since 2026-09-21
 */
@ExtendWith(MockitoExtension.class)
class ApplicationClientScopeRepositoryImplTest {

    private static final String APP_ID = "client-a";

    @Mock
    private ApplicationClientScopeMapper applicationClientScopeMapper;

    private CacheService cacheService;
    private ApplicationClientScopeRepositoryImpl repository;

    @BeforeEach
    void setUp() {
        cacheService = CacheServiceTestSupport.inMemory();
        repository = spy(new ApplicationClientScopeRepositoryImpl(cacheService));
        ReflectionTestUtils.setField(repository, "baseMapper", applicationClientScopeMapper);
    }

    @Test
    void protocolQueryHitsDatabaseOnlyOnce() {
        when(applicationClientScopeMapper.listByAppIdForProtocol(APP_ID))
                .thenReturn(Collections.singletonList(new ApplicationClientScope().setAppId(APP_ID)));

        List<ApplicationClientScope> first = repository.listByAppIdForProtocol(APP_ID);
        List<ApplicationClientScope> second = repository.listByAppIdForProtocol(APP_ID);

        assertThat(first).hasSize(1);
        assertThat(second).hasSize(1);
        verify(applicationClientScopeMapper, times(1)).listByAppIdForProtocol(APP_ID);
    }

    @Test
    void replaceByAppIdEvictsProtocolCache() {
        when(applicationClientScopeMapper.listByAppIdForProtocol(APP_ID))
                .thenReturn(Collections.emptyList());
        // ServiceImpl 的删除/批量写需要 MyBatis 元数据，这里只桩掉这两个内部调用，聚焦失效行为。
        doReturn(Collections.emptyList()).when(repository).list(any(com.baomidou.mybatisplus.core.conditions.Wrapper.class));
        doReturn(true).when(repository).saveBatch(any());
        repository.listByAppIdForProtocol(APP_ID);

        repository.replaceByAppId("tenant-a", APP_ID, Arrays.asList("openid", "profile"));
        repository.listByAppIdForProtocol(APP_ID);

        verify(applicationClientScopeMapper, times(2)).listByAppIdForProtocol(APP_ID);
    }

    @Test
    void removeByAppIdEvictsProtocolCache() {
        when(applicationClientScopeMapper.listByAppIdForProtocol(APP_ID))
                .thenReturn(Collections.emptyList());
        doReturn(true).when(repository).remove(any(com.baomidou.mybatisplus.core.conditions.Wrapper.class));
        repository.listByAppIdForProtocol(APP_ID);

        repository.removeByAppId(APP_ID);
        repository.listByAppIdForProtocol(APP_ID);

        verify(applicationClientScopeMapper, times(2)).listByAppIdForProtocol(APP_ID);
    }

    @Test
    void blankAppIdShortCircuitsWithoutCacheOrDatabase() {
        assertThat(repository.listByAppIdForProtocol(" ")).isEmpty();
        verify(applicationClientScopeMapper, never()).listByAppIdForProtocol(any());
    }

    @Test
    void replaceByAppIdPreservesRetainedScopeConsentPolicy() {
        ApplicationClientScope retained = new ApplicationClientScope()
                .setId(1L)
                .setTenantId("tenant-a")
                .setAppId(APP_ID)
                .setScopeCode("openid")
                .setAutoApprove(Boolean.TRUE);
        ApplicationClientScope removed = new ApplicationClientScope()
                .setId(2L)
                .setTenantId("tenant-a")
                .setAppId(APP_ID)
                .setScopeCode("legacy")
                .setAutoApprove(Boolean.FALSE);
        doReturn(Arrays.asList(retained, removed)).when(repository)
                .list(any(com.baomidou.mybatisplus.core.conditions.Wrapper.class));
        doReturn(true).when(repository).remove(any(com.baomidou.mybatisplus.core.conditions.Wrapper.class));
        doReturn(true).when(repository).saveBatch(any());

        repository.replaceByAppId("tenant-a", APP_ID, Arrays.asList("openid", "profile"));

        org.mockito.ArgumentCaptor<List<ApplicationClientScope>> savedRecords =
                org.mockito.ArgumentCaptor.forClass((Class) List.class);
        verify(repository).saveBatch(savedRecords.capture());
        assertThat(savedRecords.getValue()).usingRecursiveFieldByFieldElementComparator()
                .containsExactly(new ApplicationClientScope()
                        .setTenantId("tenant-a")
                        .setAppId(APP_ID)
                        .setScopeCode("profile")
                        .setAutoApprove(Boolean.FALSE));
        verify(repository).remove(any(com.baomidou.mybatisplus.core.conditions.Wrapper.class));
        assertThat(repository.listByAppIdForProtocol(APP_ID)).isEmpty();
        verify(applicationClientScopeMapper).listByAppIdForProtocol(APP_ID);
    }

    @Test
    void replaceByEmptyScopeSetRemovesAllAssociations() {
        doReturn(true).when(repository).remove(any(com.baomidou.mybatisplus.core.conditions.Wrapper.class));

        repository.replaceByAppId("tenant-a", APP_ID, Collections.emptySet());

        verify(repository).remove(any(com.baomidou.mybatisplus.core.conditions.Wrapper.class));
        verify(repository, never()).list(any(com.baomidou.mybatisplus.core.conditions.Wrapper.class));
        verify(repository, never()).saveBatch(any());
    }
}
