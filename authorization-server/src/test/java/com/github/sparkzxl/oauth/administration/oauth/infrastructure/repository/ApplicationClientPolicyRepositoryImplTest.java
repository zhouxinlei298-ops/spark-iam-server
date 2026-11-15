package com.github.sparkzxl.oauth.administration.oauth.infrastructure.repository;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.github.sparkzxl.cache.service.CacheService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClientPolicy;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper.ApplicationClientPolicyMapper;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.cache.ClientProtocolSnapshotCache;
import com.github.sparkzxl.oauth.administration.support.CacheServiceTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 协议客户端策略行跨请求复用测试。
 *
 * <p>策略行承载 jwks、token endpoint 认证方式与 ACR 下限，属于安全敏感配置：缓存必须在
 * 策略写路径（保存、更新、按主键删除）后立即失效。</p>
 *
 * @author zhouxinlei
 * @since 2026-09-21
 */
@ExtendWith(MockitoExtension.class)
class ApplicationClientPolicyRepositoryImplTest {

    private static final String APP_ID = "master";

    @Mock
    private ApplicationClientPolicyMapper applicationClientPolicyMapper;

    private CacheService cacheService;
    private ClientProtocolSnapshotCache protocolSnapshotCache;
    private ApplicationClientPolicyRepositoryImpl repository;

    @BeforeEach
    void setUp() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                ApplicationClientPolicy.class);
        cacheService = CacheServiceTestSupport.inMemory();
        protocolSnapshotCache = new ClientProtocolSnapshotCache(cacheService, 60L);
        repository = new ApplicationClientPolicyRepositoryImpl(protocolSnapshotCache);
        ReflectionTestUtils.setField(repository, "baseMapper", applicationClientPolicyMapper);
    }

    @Test
    void protocolReadHitsDatabaseOnlyOnceUntilInvalidated() {
        when(applicationClientPolicyMapper.getByAppIdForProtocol(APP_ID)).thenReturn(row());

        assertThat(repository.getByAppIdForProtocol(APP_ID)).isNotNull();
        assertThat(repository.getByAppIdForProtocol(APP_ID)).isNotNull();
        verify(applicationClientPolicyMapper, times(1)).getByAppIdForProtocol(APP_ID);
    }

    @Test
    void updateEvictsProtocolCache() {
        when(applicationClientPolicyMapper.getByAppIdForProtocol(APP_ID)).thenReturn(row());
        when(applicationClientPolicyMapper.update(any(ApplicationClientPolicy.class), any())).thenReturn(1);
        repository.getByAppIdForProtocol(APP_ID);

        assertThat(repository.update(row(), null)).isTrue();
        repository.getByAppIdForProtocol(APP_ID);

        verify(applicationClientPolicyMapper, times(2)).getByAppIdForProtocol(APP_ID);
    }

    @Test
    void removeByIdResolvesAppIdAndEvictsProtocolCache() {
        ApplicationClientPolicy row = row();
        row.setId(9L);
        when(applicationClientPolicyMapper.getByAppIdForProtocol(APP_ID)).thenReturn(row);
        when(applicationClientPolicyMapper.selectById(9L)).thenReturn(row);
        when(applicationClientPolicyMapper.deleteById(9L)).thenReturn(1);
        repository.getByAppIdForProtocol(APP_ID);

        assertThat(repository.removeById(9L)).isTrue();
        repository.getByAppIdForProtocol(APP_ID);

        verify(applicationClientPolicyMapper, times(2)).getByAppIdForProtocol(APP_ID);
    }

    @Test
    void missingPolicyIsNotNegativelyCachedSoLaterInsertIsVisible() {
        when(applicationClientPolicyMapper.getByAppIdForProtocol(APP_ID)).thenReturn(null);

        assertThat(repository.getByAppIdForProtocol(APP_ID)).isNull();
        assertThat(repository.getByAppIdForProtocol(APP_ID)).isNull();

        verify(applicationClientPolicyMapper, times(2)).getByAppIdForProtocol(APP_ID);
    }

    private static ApplicationClientPolicy row() {
        return new ApplicationClientPolicy()
                .setAppId(APP_ID)
                .setTenantId("master")
                .setTokenEndpointAuthMethod("client_secret_post");
    }
}
