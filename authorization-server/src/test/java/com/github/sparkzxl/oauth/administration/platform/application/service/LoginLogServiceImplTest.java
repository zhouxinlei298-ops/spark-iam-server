package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.AbstractWrapper;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import com.github.sparkzxl.oauth.administration.platform.application.model.MyLoginLogVO;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.LoginLogRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.LoginLog;
import com.github.sparkzxl.oauth.administration.shared.application.port.AuthenticatedUserContext;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.security.RequestContextAuthenticatedUserContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 登录日志服务实现测试。
 *
 * @author zhouxinlei
 * @since 2026-09-22
 */
class LoginLogServiceImplTest {

    private final LoginLogRepository loginLogRepository = mock(LoginLogRepository.class);
    private final LoginLogServiceImpl loginLogService = new LoginLogServiceImpl(loginLogRepository,
            mock(com.github.sparkzxl.oauth.administration.principal.domain.repository.UserRepository.class),
            new RequestContextAuthenticatedUserContext());

    @BeforeEach
    void setUp() {
        // LambdaQueryWrapper 需要实体元数据；单测没有 MyBatis 启动过程，这里显式初始化一次。
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), LoginLog.class);
    }

    @Test
    @SuppressWarnings("unchecked")
    void latestByTenantAndUserReturnsOnlyTheSelfServiceViewFields() {
        LoginLog loginLog = new LoginLog()
                .setId(9L)
                .setTenantId("tenant-a")
                .setUserId(42L)
                .setUserName("Alice")
                .setAccount("alice")
                .setStatus(Boolean.TRUE)
                .setLoginDate(LocalDateTime.of(2026, 9, 22, 10, 20, 30))
                .setRequestIp("192.168.10.24")
                .setBrowser("Chrome")
                .setBrowserVersion("120")
                .setOperatingSystem("Mac OS X")
                .setLocation("Hangzhou")
                .setDescription("login success")
                .setUa("Mozilla/5.0 test");
        when(loginLogRepository.list(any(Wrapper.class))).thenReturn(Collections.singletonList(loginLog));

        List<MyLoginLogVO> result = loginLogService.latestByTenantAndUser("tenant-a", 42L, 5);

        assertThat(result).hasSize(1);
        MyLoginLogVO view = result.get(0);
        assertThat(view.getLoginDate()).isEqualTo(LocalDateTime.of(2026, 9, 22, 10, 20, 30));
        assertThat(view.getSuccess()).isTrue();
        assertThat(view.getRequestIp()).isEqualTo("192.168.10.*");
        assertThat(view.getBrowser()).isEqualTo("Chrome");
        assertThat(view.getOperatingSystem()).isEqualTo("Mac OS X");
        assertThat(view.getDescription()).isEqualTo("login success");

        @SuppressWarnings("rawtypes")
        ArgumentCaptor<AbstractWrapper> captor = ArgumentCaptor.forClass(AbstractWrapper.class);
        verify(loginLogRepository).list(captor.capture());
        // MyBatis-Plus 会延迟参数注册到 SQL 片段物化时；此处强制触发。
        assertThat(captor.getValue().getSqlSegment())
                .contains("tenant_id =").contains("user_id =").contains("limit 5");
        assertThat(captor.getValue().getParamNameValuePairs().values())
                .containsExactlyInAnyOrder("tenant-a", 42L);
    }

    @Test
    @SuppressWarnings("unchecked")
    void pageByTenantAndUserFiltersOrdersAndReturnsTotal() {
        LoginLog loginLog = new LoginLog()
                .setId(9L)
                .setTenantId("tenant-a")
                .setUserId(42L)
                .setAccount("alice")
                .setStatus(Boolean.TRUE)
                .setLoginDate(LocalDateTime.of(2026, 9, 22, 10, 20, 30))
                .setRequestIp("192.168.10.24")
                .setBrowser("Chrome")
                .setBrowserVersion("120")
                .setOperatingSystem("Mac OS X")
                .setLocation("Hangzhou")
                .setDescription("login success")
                .setUa("Mozilla/5.0 test");
        Page<LoginLog> entityPage = new Page<>(2, 10, 21);
        entityPage.setRecords(Collections.singletonList(loginLog));
        when(loginLogRepository.page(any(Page.class), any(Wrapper.class))).thenReturn(entityPage);

        Page<MyLoginLogVO> result = loginLogService.pageByTenantAndUser("tenant-a", 42L, 2, 10);

        assertThat(result.getCurrent()).isEqualTo(2L);
        assertThat(result.getSize()).isEqualTo(10L);
        assertThat(result.getTotal()).isEqualTo(21L);
        assertThat(result.getRecords()).hasSize(1);
        assertThat(result.getRecords().get(0).getRequestIp()).isEqualTo("192.168.10.*");
        assertThat(result.getRecords().get(0).getBrowser()).isEqualTo("Chrome");

        ArgumentCaptor<Page> pageCaptor = ArgumentCaptor.forClass(Page.class);
        ArgumentCaptor<AbstractWrapper> captor = ArgumentCaptor.forClass(AbstractWrapper.class);
        verify(loginLogRepository).page(pageCaptor.capture(), captor.capture());
        assertThat(pageCaptor.getValue().getCurrent()).isEqualTo(2L);
        assertThat(pageCaptor.getValue().getSize()).isEqualTo(10L);
        assertThat(captor.getValue().getSqlSegment())
                .contains("tenant_id =").contains("user_id =")
                .contains("login_date DESC").contains("id DESC");
        assertThat(captor.getValue().getParamNameValuePairs().values())
                .containsExactlyInAnyOrder("tenant-a", 42L);
    }

    @Test
    void pageByTenantAndUserRejectsAnOversizedPage() {
        assertThatThrownBy(() -> loginLogService.pageByTenantAndUser("tenant-a", 42L, 1, 101))
                .hasMessageContaining("每页数量不能超过100");

        verify(loginLogRepository, never()).page(any(Page.class), any(Wrapper.class));
    }
}
