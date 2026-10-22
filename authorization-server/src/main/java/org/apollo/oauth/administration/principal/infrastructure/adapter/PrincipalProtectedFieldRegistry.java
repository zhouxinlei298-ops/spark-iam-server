package org.apollo.oauth.administration.principal.infrastructure.adapter;

import java.util.Collection;
import java.util.Collections;
import java.util.Arrays;
import org.apollo.oauth.administration.principal.infrastructure.entity.User;
import org.apollo.oauth.administration.principal.infrastructure.mapper.UserMapper;
import org.apollo.oauth.administration.principal.infrastructure.entity.SocialUser;
import org.apollo.oauth.administration.principal.infrastructure.mapper.SocialUserMapper;
import org.apollo.oauth.administration.principal.infrastructure.entity.Enterprise;
import org.apollo.oauth.administration.principal.infrastructure.mapper.EnterpriseMapper;
import org.apollo.oauth.administration.principal.infrastructure.entity.EnterpriseAuth;
import org.apollo.oauth.administration.principal.infrastructure.mapper.EnterpriseAuthMapper;
import org.apollo.oauth.administration.principal.infrastructure.entity.EnterpriseSubject;
import org.apollo.oauth.administration.principal.infrastructure.mapper.EnterpriseSubjectMapper;
import org.apollo.oauth.administration.platform.application.port.ProtectedFieldRegistryPort;
import org.apollo.oauth.administration.platform.application.model.ProtectedEntityDescriptor;
import org.apollo.protection.sdk.mapping.ProtectedEntityScanner;
import org.springframework.stereotype.Component;

/**
 * principal 显式拥有 User/SocialUser/Enterprise 系列实体及批量字段访问的注册。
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
            EnterpriseMapper enterpriseMapper,
            EnterpriseAuthMapper enterpriseAuthMapper,
            EnterpriseSubjectMapper enterpriseSubjectMapper) {
        this.descriptors = Collections.unmodifiableList(Arrays.asList(
                new ProtectedEntityDescriptor("user", User.class,
                        new StaticProtectedFieldBulkAdapter<>(userMapper, User.class, scanner)),
                new ProtectedEntityDescriptor("socialUser", SocialUser.class,
                        new StaticProtectedFieldBulkAdapter<>(socialUserMapper, SocialUser.class, scanner)),
                new ProtectedEntityDescriptor("enterprise", Enterprise.class,
                        new StaticProtectedFieldBulkAdapter<>(enterpriseMapper, Enterprise.class, scanner)),
                new ProtectedEntityDescriptor("enterpriseAuth", EnterpriseAuth.class,
                        new StaticProtectedFieldBulkAdapter<>(enterpriseAuthMapper, EnterpriseAuth.class, scanner)),
                new ProtectedEntityDescriptor("enterpriseSubject", EnterpriseSubject.class,
                        new StaticProtectedFieldBulkAdapter<>(enterpriseSubjectMapper, EnterpriseSubject.class, scanner))));
    }

    @Override
    public Collection<ProtectedEntityDescriptor> descriptors() {
        return descriptors;
    }
}
