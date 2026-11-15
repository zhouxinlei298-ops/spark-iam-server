package com.github.sparkzxl.oauth.protection.application.model;

import com.github.sparkzxl.protection.sdk.descriptor.ProtectionDescriptor;

/**
 * 批量任务字段的执行目标。
 *
 * <p>把 JSON 目录中的宿主实体标识、主体类型和保护字段描述绑定为一个不可变目标，供任务执行器和转换器
 * 在批次处理期间复用；不携带任何明文、密文或密钥信息。</p>
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-14
 */
public class ProtectionFieldTarget {

    private final String entityName;
    private final String ownerType;
    private final ProtectionDescriptor descriptor;

    /**
     * 创建字段执行目标。
     *
     * @param entityName 宿主实体标识
     * @param ownerType  主体类型编码
     * @param descriptor 保护字段描述
     */
    public ProtectionFieldTarget(String entityName, String ownerType, ProtectionDescriptor descriptor) {
        if (entityName == null || entityName.trim().isEmpty()
                || ownerType == null || ownerType.trim().isEmpty() || descriptor == null) {
            throw new IllegalArgumentException("protection field target is incomplete");
        }
        this.entityName = entityName.trim();
        this.ownerType = ownerType.trim();
        this.descriptor = descriptor;
    }

    public String getEntityName() {
        return entityName;
    }

    public String getOwnerType() {
        return ownerType;
    }

    public ProtectionDescriptor getDescriptor() {
        return descriptor;
    }

    /**
     * 返回字段唯一键，用于按主体类型和字段编码定位执行目标。
     *
     * @param ownerType 主体类型
     * @param fieldCode 字段编码
     * @return 唯一键
     */
    public static String key(String ownerType, String fieldCode) {
        return ownerType + ':' + fieldCode;
    }
}
