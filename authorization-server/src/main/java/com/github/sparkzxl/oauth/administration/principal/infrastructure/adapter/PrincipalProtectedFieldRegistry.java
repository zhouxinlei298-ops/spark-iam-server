package com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter;

import java.util.Collection;
import java.util.Collections;
import java.util.Arrays;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.User;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.UserMapper;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.SocialUser;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.SocialUserMapper;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Enterprise;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.EnterpriseMapper;
import com.github.sparkzxl.oauth.administration.platform.application.port.ProtectedFieldRegistryPort;
import com.github.sparkzxl.oauth.administration.platform.application.model.ProtectedEntityDescriptor;
import com.github.sparkzxl.protection.sdk.mapping.ProtectedEntityScanner;
import org.springframework.stereotype.Component;

/**
 * principal 显式拥有 User/SocialUser/Enterprise 实体及批量字段访问的注册。
 *
 * @author zhouxinlei
 * @since 2026-10-23
 */
@Component
public class PrincipalProtectedFieldRegistry implements ProtectedFieldRegistryPort {
    private final Collection<ProtectedEntityDescriptor> descriptors;

    public PrincipalProtectedFieldRegistry(ProtectedEntityScanner scanner,
            UserMapper userMapper,
            SocialUserMapper socialUserMapper,
            EnterpriseMapper enterpriseMapper) {
        this.descriptors = Collections.unmodifiableList(Arrays.asList(
                new ProtectedEntityDescriptor("user", User.class,
                        new StaticProtectedFieldBulkAdapter<>(userMapper, User.class, scanner)),
                new ProtectedEntityDescriptor("socialUser", SocialUser.class,
                        new StaticProtectedFieldBulkAdapter<>(socialUserMapper, SocialUser.class, scanner)),
                new ProtectedEntityDescriptor("enterprise", Enterprise.class,
                        new StaticProtectedFieldBulkAdapter<>(enterpriseMapper, Enterprise.class, scanner))));
    }

    @Override
    public Collection<ProtectedEntityDescriptor> descriptors() {
        return descriptors;
    }
}
