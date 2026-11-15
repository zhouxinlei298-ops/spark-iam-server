package com.github.sparkzxl.oauth.administration.authentication.infrastructure.repository;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.github.sparkzxl.cache.service.CacheService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantAuthPageProfile;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.mapper.TenantAuthPageProfileMapper;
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
 * 租户认证页品牌配置行缓存测试。
 *
 * <p>登录页每次渲染都会读取本行（真实环境实测同一行跨请求重复读取）。缓存按租户行复用，
 * 并在管理端保存/发布等写路径立即失效，避免品牌配置变更延迟生效。</p>
 *
 * @author zhouxinlei
 * @since 2026-09-21
 */
@ExtendWith(MockitoExtension.class)
class TenantAuthPageProfileRepositoryImplTest {

    private static final String TENANT = "master";

    @Mock
    private TenantAuthPageProfileMapper tenantAuthPageProfileMapper;

    private CacheService cacheService;
    private TenantAuthPageProfileRepositoryImpl repository;

    @BeforeEach
    void setUp() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                TenantAuthPageProfile.class);
        cacheService = CacheServiceTestSupport.inMemory();
        repository = new TenantAuthPageProfileRepositoryImpl(cacheService);
        ReflectionTestUtils.setField(repository, "baseMapper", tenantAuthPageProfileMapper);
    }

    @Test
    void profileRowIsReadOnceUntilInvalidated() {
        when(tenantAuthPageProfileMapper.selectByTenantId(TENANT)).thenReturn(row());

        assertThat(repository.findByTenantId(TENANT)).isPresent();
        assertThat(repository.findByTenantId(TENANT)).isPresent();

        verify(tenantAuthPageProfileMapper, times(1)).selectByTenantId(TENANT);
    }

    @Test
    void updateEvictsProfileCache() {
        when(tenantAuthPageProfileMapper.selectByTenantId(TENANT)).thenReturn(row());
        when(tenantAuthPageProfileMapper.update(any(TenantAuthPageProfile.class), any())).thenReturn(1);
        repository.findByTenantId(TENANT);

        assertThat(repository.update(row(), null)).isTrue();
        repository.findByTenantId(TENANT);

        verify(tenantAuthPageProfileMapper, times(2)).selectByTenantId(TENANT);
    }

    @Test
    void saveEvictsProfileCache() {
        when(tenantAuthPageProfileMapper.selectByTenantId(TENANT)).thenReturn(row());
        when(tenantAuthPageProfileMapper.insert(any(TenantAuthPageProfile.class))).thenReturn(1);
        repository.findByTenantId(TENANT);

        assertThat(repository.save(row())).isTrue();
        repository.findByTenantId(TENANT);

        verify(tenantAuthPageProfileMapper, times(2)).selectByTenantId(TENANT);
    }

    @Test
    void removeByIdResolvesTenantAndEvictsProfileCache() {
        TenantAuthPageProfile row = row();
        row.setId(5L);
        when(tenantAuthPageProfileMapper.selectByTenantId(TENANT)).thenReturn(row);
        when(tenantAuthPageProfileMapper.selectById(5L)).thenReturn(row);
        when(tenantAuthPageProfileMapper.deleteById(5L)).thenReturn(1);
        repository.findByTenantId(TENANT);

        assertThat(repository.removeById(5L)).isTrue();
        repository.findByTenantId(TENANT);

        verify(tenantAuthPageProfileMapper, times(2)).selectByTenantId(TENANT);
    }

    @Test
    void blankTenantShortCircuitsWithoutCacheOrDatabase() {
        assertThat(repository.findByTenantId(" ")).isEmpty();
    }

    private static TenantAuthPageProfile row() {
        return new TenantAuthPageProfile().setTenantId(TENANT).setStatus("ENABLED");
    }
}
