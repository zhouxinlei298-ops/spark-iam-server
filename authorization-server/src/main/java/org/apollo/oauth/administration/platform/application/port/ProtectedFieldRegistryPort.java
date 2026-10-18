package org.apollo.oauth.administration.platform.application.port;

import java.util.Collection;
import org.apollo.oauth.administration.platform.application.model.ProtectedEntityDescriptor;

/** 业务领域主动注册受保护实体；新增实体不修改 protection 的业务识别逻辑。 */
public interface ProtectedFieldRegistryPort {
    Collection<ProtectedEntityDescriptor> descriptors();
}
