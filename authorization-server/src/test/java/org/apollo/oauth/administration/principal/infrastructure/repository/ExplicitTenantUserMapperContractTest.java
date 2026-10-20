package org.apollo.oauth.administration.principal.infrastructure.repository;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.plugins.InterceptorIgnoreHelper;
import org.apollo.oauth.administration.principal.infrastructure.entity.ExplicitTenantUser;
import org.apollo.oauth.administration.principal.infrastructure.entity.User;
import org.apollo.oauth.administration.principal.infrastructure.mapper.ExplicitTenantUserMapper;
import org.apollo.oauth.administration.principal.infrastructure.mapper.UserMapper;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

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
}
