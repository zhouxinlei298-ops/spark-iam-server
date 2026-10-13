package org.apollo.oauth.administration.protection.application.port;

import org.apollo.protection.sdk.descriptor.ProtectionDescriptor;

/**
 * <p>
 * 历史受保护字段值解密器解析端口
 * </p>
 * <p>
 * 应用层只依赖本端口获取字段对应的解密器；历史值来源判定与数据保护端点调用由基础设施适配器实现。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-23 00:00:00
 */
public interface LegacyProtectedValueDecryptorResolver {

    /**
     * 获取字段对应的历史值解密器
     *
     * @param descriptor 保护字段描述符
     * @return 历史值解密器
     */
    LegacyProtectedValueDecryptor require(ProtectionDescriptor descriptor);
}
