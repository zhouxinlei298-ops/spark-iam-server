package com.github.sparkzxl.oauth.administration.oauth.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.github.sparkzxl.cache.service.CacheService;
import com.github.sparkzxl.core.entity.cache.CacheKey;
import java.util.function.Function;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationMfa;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper.ApplicationMfaMapper;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.cache.ApplicationMfaAppSceneCacheKeyBuilder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * ApplicationMfaRepositoryImpl 单元测试
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@ExtendWith(MockitoExtension.class)
class ApplicationMfaRepositoryImplTest {

    private static final String APP_ID = "app-1";
    private static final String LOGIN_SCENE = "login";
    private static final String WORK_ORDER_SCENE = "work_order_execute";

    @Mock
    private CacheService cacheService;
    @Mock
    private ApplicationMfaMapper applicationMfaMapper;

    private ApplicationMfaRepositoryImpl repository;

    @BeforeEach
    void setUp() {
        repository = new ApplicationMfaRepositoryImpl(cacheService);
        ReflectionTestUtils.setField(repository, "baseMapper", applicationMfaMapper);
    }

    @Test
    void getMfaByAppIdAndSceneReadsPolicyThroughCache() {
        ApplicationMfa expected = new ApplicationMfa()
                .setAppId(APP_ID)
                .setScene(LOGIN_SCENE)
                .setEnabled(Boolean.TRUE);
        CacheKey cacheKey = new ApplicationMfaAppSceneCacheKeyBuilder().key(APP_ID, LOGIN_SCENE);
        doReturn(expected).when(cacheService).get(
                eq(cacheKey),
                org.mockito.ArgumentMatchers.<Function<CacheKey, ApplicationMfa>>any(),
                org.mockito.ArgumentMatchers.any());

        ApplicationMfa actual = repository.getMfaByAppIdAndScene(APP_ID, LOGIN_SCENE);

        assertSame(expected, actual);
        verify(cacheService).get(eq(cacheKey), any(), any(boolean[].class));
        verifyNoInteractions(applicationMfaMapper);
    }

    @Test
    void updateClearsOriginalAndUpdatedAppSceneCacheKeys() {
        ApplicationMfa original = new ApplicationMfa()
                .setId(1L)
                .setAppId(APP_ID)
                .setScene(LOGIN_SCENE);
        ApplicationMfa updated = new ApplicationMfa()
                .setId(1L)
                .setAppId(APP_ID)
                .setScene(WORK_ORDER_SCENE);
        Wrapper<ApplicationMfa> wrapper = new LambdaUpdateWrapper<ApplicationMfa>()
                .eq(ApplicationMfa::getId, 1L);
        when(applicationMfaMapper.selectById(1L)).thenReturn(original);
        when(applicationMfaMapper.update(updated, wrapper)).thenReturn(1);

        boolean updatedResult = repository.update(updated, wrapper);

        assertTrue(updatedResult);
        verify(cacheService).del(new ApplicationMfaAppSceneCacheKeyBuilder().key(APP_ID, LOGIN_SCENE));
        verify(cacheService).del(new ApplicationMfaAppSceneCacheKeyBuilder().key(APP_ID, WORK_ORDER_SCENE));
    }
}
