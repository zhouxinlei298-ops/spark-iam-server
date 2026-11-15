package com.github.sparkzxl.oauth.administration.oauth.infrastructure.repository;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.github.sparkzxl.cache.service.CacheService;
import java.util.Arrays;
import java.util.Collections;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.OauthScope;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper.OauthScopeMapper;
import com.github.sparkzxl.oauth.administration.support.CacheServiceTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 全局 Scope 标志目录缓存测试（C3-3）。
 *
 * <p>同意判定在一次授权交互里会多次读取 {@code consent_required} / {@code display_on_consent} 目录；
 * 缓存后同一标志只打库一次，Scope 写路径必须立即失效。</p>
 *
 * @author zhouxinlei
 * @since 2026-09-21
 */
@ExtendWith(MockitoExtension.class)
class OauthScopeRepositoryImplTest {

    @Mock
    private OauthScopeMapper oauthScopeMapper;

    private CacheService cacheService;
    private OauthScopeRepositoryImpl repository;

    @BeforeEach
    void setUp() {
        // LambdaQueryWrapper 需要实体元数据；单测没有 MyBatis 启动过程，这里显式初始化一次。
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), OauthScope.class);
        cacheService = CacheServiceTestSupport.inMemory();
        repository = spy(new OauthScopeRepositoryImpl(cacheService));
        ReflectionTestUtils.setField(repository, "baseMapper", oauthScopeMapper);
    }

    @Test
    void consentRequiredDirectoryIsReadOnceUntilInvalidated() {
        // ServiceImpl.list(...) 需要 MyBatis 元数据，这里直接桩掉底层查询，聚焦缓存与失效行为。
        doReturn(Collections.singletonList(new OauthScope().setScopeCode("offline_access")))
                .when(repository).list(any());
        // 桩底层写库：走真实 save 覆盖方法（含失效），只把 MyBatis 依赖替换掉。
        when(oauthScopeMapper.insert(any(OauthScope.class))).thenReturn(1);

        assertThat(repository.listConsentRequiredScopeCodes()).containsExactly("offline_access");
        assertThat(repository.listConsentRequiredScopeCodes()).containsExactly("offline_access");
        verify(repository, times(1)).list(any());

        repository.save(new OauthScope().setScopeCode("new_scope"));
        repository.listConsentRequiredScopeCodes();
        verify(repository, times(2)).list(any());
    }

    @Test
    void hiddenFromConsentDirectoryIsReadOnceUntilInvalidated() {
        doReturn(Collections.emptyList()).when(repository).list(any());
        when(oauthScopeMapper.deleteById(1L)).thenReturn(1);

        repository.listHiddenFromConsentScopeCodes();
        repository.listHiddenFromConsentScopeCodes();
        verify(repository, times(1)).list(any());

        repository.removeById(1L);
        repository.listHiddenFromConsentScopeCodes();
        verify(repository, times(2)).list(any());
    }

    @Test
    void returnedSetIsADefensiveCopy() {
        doReturn(Collections.singletonList(new OauthScope().setScopeCode("openid")))
                .when(repository).list(any());

        repository.listDiscoveryEnabledScopeCodes().add("injected");

        assertThat(repository.listDiscoveryEnabledScopeCodes()).containsExactly("openid");
    }

    @Test
    void scopeDirectoryIsReadOnceForRepeatedLookups() {
        doReturn(Arrays.asList(new OauthScope().setScopeCode("openid"), new OauthScope().setScopeCode("profile")))
                .when(repository).list(any());

        assertThat(repository.listByScopeCodes(Arrays.asList("openid", "profile"))).hasSize(2);
        assertThat(repository.listByScopeCodes(Collections.singletonList("openid"))).hasSize(1);
        // 同意页渲染、最小 ACR 查询与 scope 校验共用同一份全局目录，只允许打库一次。
        verify(repository, times(1)).list(any());
    }

    @Test
    void scopeWriteEvictsDirectoryCache() {
        doReturn(Collections.singletonList(new OauthScope().setScopeCode("openid")))
                .when(repository).list(any());
        when(oauthScopeMapper.insert(any(OauthScope.class))).thenReturn(1);
        repository.listByScopeCodes(Collections.singletonList("openid"));

        repository.save(new OauthScope().setScopeCode("new_scope"));
        repository.listByScopeCodes(Collections.singletonList("openid"));

        verify(repository, times(2)).list(any());
    }
}
