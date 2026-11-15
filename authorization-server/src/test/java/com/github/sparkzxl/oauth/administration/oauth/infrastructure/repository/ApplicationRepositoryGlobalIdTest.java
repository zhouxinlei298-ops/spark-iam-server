package com.github.sparkzxl.oauth.administration.oauth.infrastructure.repository;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.github.sparkzxl.cache.service.CacheService;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.Application;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper.ApplicationMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.test.util.ReflectionTestUtils;
import java.lang.reflect.Method;
import java.sql.SQLIntegrityConstraintViolationException;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.any;

class ApplicationRepositoryGlobalIdTest {
    private ApplicationMapper mapper;
    private CacheService cache;
    private ApplicationRepositoryImpl repository;

    @BeforeEach
    void setUp() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), Application.class);
        mapper = mock(ApplicationMapper.class);
        cache = mock(CacheService.class);
        repository = new ApplicationRepositoryImpl(cache);
        ReflectionTestUtils.setField(repository, "baseMapper", mapper);
    }

    @Test
    void existenceCheckBypassesCacheAndRetainsDeletedNamespace() throws Exception {
        when(mapper.countByAppIdGlobally("taken-id")).thenReturn(1L, 0L);
        assertThat(repository.existsByAppIdGlobally("taken-id")).isTrue();
        assertThat(repository.existsByAppIdGlobally("taken-id")).isFalse();
        verifyNoInteractions(cache);
        verify(mapper, times(2)).countByAppIdGlobally("taken-id");
        Method method = ApplicationMapper.class.getMethod("countByAppIdGlobally", String.class);
        assertThat(method.getAnnotation(InterceptorIgnore.class).tenantLine()).isEqualTo("true");
        assertThat(String.join(" ", method.getAnnotation(Select.class).value()))
                .contains("WHERE app_id = #{appId}").doesNotContain("tenant_id", "is_delete");
    }

    @Test
    void concurrentNamespaceViolationBecomesBusinessErrorWithoutCaching() {
        DuplicateKeyException collision = new DuplicateKeyException("insert failed",
                new SQLIntegrityConstraintViolationException("Duplicate entry for key 'sys_application.uk_application_app_id'"));
        when(mapper.insert(any(Application.class))).thenThrow(collision);
        assertThatThrownBy(() -> repository.save(new Application().setAppId("taken-id")))
                .isInstanceOf(RuntimeException.class).isNotInstanceOf(DuplicateKeyException.class)
                .hasMessageContaining("应用标识已被使用");
        verifyNoInteractions(cache);
    }

    @Test
    void unrelatedConstraintFailureIsNotMisclassified() {
        DuplicateKeyException collision = new DuplicateKeyException("Duplicate entry for key 'PRIMARY'");
        when(mapper.insert(any(Application.class))).thenThrow(collision);
        assertThatThrownBy(() -> repository.save(new Application().setAppId("new-id"))).isSameAs(collision);
        verifyNoInteractions(cache);
    }
}
