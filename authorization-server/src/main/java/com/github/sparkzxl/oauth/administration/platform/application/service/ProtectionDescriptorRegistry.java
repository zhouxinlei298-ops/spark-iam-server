package com.github.sparkzxl.oauth.administration.platform.application.service;

import java.util.Collection;
import com.github.sparkzxl.protection.sdk.descriptor.ProtectedFieldDescriptorLoader;
import com.github.sparkzxl.protection.sdk.descriptor.ProtectionDescriptor;
import com.github.sparkzxl.protection.sdk.descriptor.ProtectionDescriptorCatalog;
import com.github.sparkzxl.protection.sdk.descriptor.ProtectionDescriptorResolver;
import com.github.sparkzxl.protection.sdk.descriptor.config.JsonProtectionDescriptorLoader;
import com.github.sparkzxl.protection.sdk.exception.ProtectedWriteException;
import com.github.sparkzxl.protection.sdk.exception.ProtectionPreparationException;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/**
 * <p>
 * 受保护字段描述符注册表
 * </p>
 *
 * <p>从 Spring 容器收集所有 {@link ProtectedFieldDescriptorLoader} 实现（当前为
 * {@link JsonProtectionDescriptorLoader}，从统一 JSON 加载），合并到不可变的
 * {@link ProtectionDescriptorCatalog}。该目录不读取明文且不管理事务，
 * 映射缺失会 fail-closed，避免未登记字段绕过保护。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-12 00:00:00
 */
@Component
public class ProtectionDescriptorRegistry implements ProtectionDescriptorResolver {

    private final ProtectionDescriptorCatalog descriptorCatalog;

    /**
     * Spring 容器构造函数，合并所有加载器来源的描述符。
     *
     * @param descriptorLoaders Spring 容器中所有 {@link ProtectedFieldDescriptorLoader} 实现，
     *                          通常为 {@link JsonProtectionDescriptorLoader}（从统一 JSON 加载全部描述符）
     */
    public ProtectionDescriptorRegistry(ObjectProvider<ProtectedFieldDescriptorLoader> descriptorLoaders) {
        ProtectionDescriptorCatalog.Builder builder = ProtectionDescriptorCatalog.builder();
        if (descriptorLoaders != null) {
            for (ProtectedFieldDescriptorLoader loader : descriptorLoaders) {
                builder.registerAll(loader.load());
            }
        }
        this.descriptorCatalog = builder.build();
    }

    /**
     * 获取。
     *
     * @param ownerType 所有者类型参数
     * @param fieldCode 字段编码参数
     * @return 处理结果
     */
    public ProtectionDescriptor get(String ownerType, String fieldCode) {
        try {
            return descriptorCatalog.get(ownerType, fieldCode);
        } catch (ProtectionPreparationException ignored) {
            throw new ProtectedWriteException("protected field descriptor is missing");
        }
    }

    /**
     * 解析服务端固定的保护字段描述；fieldCode 是保护字段编码而非动态属性物理编码。
     *
     * @param ownerType 主体类型
     * @param fieldCode 保护字段编码
     * @return 已登记的保护字段描述
     */
    @Override
    public ProtectionDescriptor resolve(String ownerType, String fieldCode) {
        return get(ownerType, fieldCode);
    }

    /**
     * 包含。
     *
     * @param ownerType 所有者类型参数
     * @param fieldCode 字段编码参数
     * @return 是否成功
     */
    public boolean contains(String ownerType, String fieldCode) {
        return descriptorCatalog.contains(ownerType, fieldCode);
    }

    /**
     * 全部。
     *
     * @return 结果列表，无匹配记录时为空
     */
    public Collection<ProtectionDescriptor> all() {
        return descriptorCatalog.all();
    }
}
