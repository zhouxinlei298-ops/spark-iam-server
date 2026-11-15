package com.github.sparkzxl.oauth.administration.oauth.infrastructure.repository;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.github.sparkzxl.cache.service.CacheService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClient;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper.ApplicationClientMapper;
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
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 协议客户端行跨请求复用测试。
 *
 * <p>一次登录的相邻请求会重复解析同一客户端快照：短 TTL 命中后不再打库；
 * 任何应用内写路径（保存、更新、按主键删除）都必须立即失效，避免禁用/改配置延迟生效。</p>
 *
 * @author zhouxinlei
 * @since 2026-09-21
 */
@ExtendWith(MockitoExtension.class)
class ApplicationClientRepositoryImplTest {

    private static final String APP_ID = "master";

    @Mock
    private ApplicationClientMapper applicationClientMapper;

    private CacheService cacheService;
    private ClientProtocolSnapshotCache protocolSnapshotCache;
    private ApplicationClientRepositoryImpl repository;

    @BeforeEach
    void setUp() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                ApplicationClient.class);
        cacheService = CacheServiceTestSupport.inMemory();
        protocolSnapshotCache = new ClientProtocolSnapshotCache(cacheService, 60L);
        repository = new ApplicationClientRepositoryImpl(protocolSnapshotCache);
        ReflectionTestUtils.setField(repository, "baseMapper", applicationClientMapper);
    }

    @Test
    void protocolReadHitsDatabaseOnlyOnceUntilInvalidated() {
        when(applicationClientMapper.getByAppId(APP_ID)).thenReturn(row());

        assertThat(repository.getByAppIdForProtocol(APP_ID)).isNotNull();
        assertThat(repository.getByAppIdForProtocol(APP_ID)).isNotNull();
        verify(applicationClientMapper, times(1)).getByAppId(APP_ID);
    }

    @Test
    void updateEvictsProtocolCache() {
        when(applicationClientMapper.getByAppId(APP_ID)).thenReturn(row());
        when(applicationClientMapper.update(any(ApplicationClient.class), any())).thenReturn(1);
        repository.getByAppIdForProtocol(APP_ID);

        assertThat(repository.update(row(), null)).isTrue();
        repository.getByAppIdForProtocol(APP_ID);

        verify(applicationClientMapper, times(2)).getByAppId(APP_ID);
    }

    @Test
    void saveEvictsProtocolCache() {
        when(applicationClientMapper.getByAppId(APP_ID)).thenReturn(row());
        when(applicationClientMapper.insert(any(ApplicationClient.class))).thenReturn(1);
        repository.getByAppIdForProtocol(APP_ID);

        assertThat(repository.save(row())).isTrue();
        repository.getByAppIdForProtocol(APP_ID);

        verify(applicationClientMapper, times(2)).getByAppId(APP_ID);
    }

    @Test
    void removeByIdResolvesAppIdAndEvictsProtocolCache() {
        ApplicationClient row = row();
        row.setId(7L);
        when(applicationClientMapper.getByAppId(APP_ID)).thenReturn(row);
        when(applicationClientMapper.selectById(7L)).thenReturn(row);
        when(applicationClientMapper.deleteById(7L)).thenReturn(1);
        repository.getByAppIdForProtocol(APP_ID);

        assertThat(repository.removeById(7L)).isTrue();
        repository.getByAppIdForProtocol(APP_ID);

        verify(applicationClientMapper, times(2)).getByAppId(APP_ID);
    }

    @Test
    void removeByAppIdEvictsProtocolCache() {
        when(applicationClientMapper.getByAppId(APP_ID)).thenReturn(row());
        when(applicationClientMapper.delete(any())).thenReturn(1);
        repository.getByAppIdForProtocol(APP_ID);

        repository.removeByAppId(APP_ID);
        repository.getByAppIdForProtocol(APP_ID);

        verify(applicationClientMapper, times(2)).getByAppId(APP_ID);
    }

    @Test
    void disabledTtlBypassesCache() {
        repository = new ApplicationClientRepositoryImpl(new ClientProtocolSnapshotCache(cacheService, 0L));
        ReflectionTestUtils.setField(repository, "baseMapper", applicationClientMapper);
        when(applicationClientMapper.getByAppId(APP_ID)).thenReturn(row());

        repository.getByAppIdForProtocol(APP_ID);
        repository.getByAppIdForProtocol(APP_ID);

        verify(applicationClientMapper, times(2)).getByAppId(APP_ID);
    }

    @Test
    void blankAppIdShortCircuitsWithoutCacheOrDatabase() {
        assertThat(repository.getByAppIdForProtocol(" ")).isNull();
        verify(applicationClientMapper, never()).getByAppId(any());
    }

    private static ApplicationClient row() {
        return new ApplicationClient().setAppId(APP_ID).setTenantId("master").setAvailable(true);
    }
}
