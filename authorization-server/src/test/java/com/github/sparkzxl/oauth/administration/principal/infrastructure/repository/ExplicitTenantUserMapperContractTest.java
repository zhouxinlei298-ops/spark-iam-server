package com.github.sparkzxl.oauth.administration.principal.infrastructure.repository;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.plugins.InterceptorIgnoreHelper;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.ExplicitTenantUser;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.User;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.ExplicitTenantUserMapper;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.UserMapper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;

/** 专用显式租户映射不能抢占普通 User 的框架 Mapper 注册或关闭其租户保护。 */
class ExplicitTenantUserMapperContractTest {
    @Test
    void mapperRegistrationOrderDoesNotChangeOrdinaryUserTenantBoundary() {
        for (boolean explicitFirst : new boolean[]{true,false}) {
            MybatisConfiguration configuration = new MybatisConfiguration();
            if (explicitFirst) {
                configuration.addMapper(ExplicitTenantUserMapper.class);
                configuration.addMapper(UserMapper.class);
            } else {
                configuration.addMapper(UserMapper.class);
                configuration.addMapper(ExplicitTenantUserMapper.class);
            }
            assertThat(TableInfoHelper.getTableInfo(User.class).getCurrentNamespace()).isEqualTo(UserMapper.class.getName());
            assertThat(TableInfoHelper.getTableInfo(ExplicitTenantUser.class).getCurrentNamespace()).isEqualTo(ExplicitTenantUserMapper.class.getName());
            assertThat(InterceptorIgnoreHelper.willIgnoreTenantLine(UserMapper.class.getName()+".selectList")).isFalse();
            assertThat(InterceptorIgnoreHelper.willIgnoreTenantLine(ExplicitTenantUserMapper.class.getName()+".selectList")).isTrue();
            assertThat(TableInfoHelper.getTableInfo(ExplicitTenantUser.class).getLogicDeleteSql(false,true))
                    .isEqualTo("is_delete=0");
        }
    }

    @Test
    void credentialLookupIncludesDisabledUsersWithinTheTrustedTenantAndUsernameScope() {
        MybatisConfiguration configuration = new MybatisConfiguration();
        configuration.addMapper(ExplicitTenantUserMapper.class);
        ExplicitTenantUserMapper mapper = mock(ExplicitTenantUserMapper.class, CALLS_REAL_METHODS);
        ExplicitTenantUser disabled = new ExplicitTenantUser();
        disabled.setId(42L);
        disabled.setStatus(false);
        ArgumentCaptor<Wrapper<ExplicitTenantUser>> query = ArgumentCaptor.forClass(Wrapper.class);
        doReturn(disabled).when(mapper).selectOne(query.capture());

        assertThat(mapper.selectCredentialVerificationSubject("tenant-a", "alice")).isSameAs(disabled);
        assertThat(query.getValue().getSqlSegment())
                .contains("tenant_id", "username")
                .doesNotContain("status");
    }
}
