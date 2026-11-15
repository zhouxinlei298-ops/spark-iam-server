package com.github.sparkzxl.oauth.administration.platform.application.port;

import java.util.Collection;
import com.github.sparkzxl.oauth.administration.platform.application.model.ProtectedEntityDescriptor;

/**
 * <p>
 * 受保护实体注册端口。
 * </p>
 *
 * <p>业务领域主动登记可保护实体及其批量访问能力；platform protection 只消费注册描述，
 * 新增业务实体时不需要修改保护领域的业务识别逻辑。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-18
 * @see com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter.PrincipalProtectedFieldRegistry
 */
public interface ProtectedFieldRegistryPort {

    /**
     * 读取业务领域注册的全部受保护实体描述。
     *
     * @return 不可变受保护实体描述集合
     */
    Collection<ProtectedEntityDescriptor> descriptors();
}
