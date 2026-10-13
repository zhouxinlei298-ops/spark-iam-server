package org.apollo.oauth.administration.protection.domain.model;

import org.apollo.protection.sdk.descriptor.ProtectionDescriptor;

/**
 * 不可变的业务动态属性保护映射。
 *
 * <p>{@code physicalFieldCode} 是业务属性表中的物理字段编码，例如 lower camelCase；
 * {@code fieldCode} 是投影表和 SDK descriptor 使用的保护字段编码。二者语义不同，即使值相近
 * 也不允许互相推导。{@code descriptor} 只包含 SDK 通用保护元数据，不携带物理编码、模板编码、
 * 表名或列名。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
public final class DynamicProtectedAttributeMapping {

    private final String templateCode;
    private final String ownerType;
    private final String physicalFieldCode;
    private final String entityName;
    private final String fieldName;
    private final String fieldCode;
    private final String purpose;
    private final String normalizer;
    private final String maskRule;
    private final String indexType;
    private final ProtectionDescriptor descriptor;

    DynamicProtectedAttributeMapping(String templateCode, String ownerType, String physicalFieldCode,
                                     String entityName, String fieldName, String fieldCode, String purpose,
                                     String normalizer, String maskRule, String indexType) {
        this.templateCode = templateCode;
        this.ownerType = ownerType;
        this.physicalFieldCode = physicalFieldCode;
        this.entityName = entityName;
        this.fieldName = fieldName;
        this.fieldCode = fieldCode;
        this.purpose = purpose;
        this.normalizer = normalizer;
        this.maskRule = maskRule;
        this.indexType = indexType;
        this.descriptor = new ProtectionDescriptor(entityName, fieldName, ownerType, fieldCode,
                purpose, normalizer, maskRule, indexType);
    }

    /**
     * 获取模板编码。
     *
     * @return 字符串结果
     */
    public String getTemplateCode() {
        return templateCode;
    }

    /**
     * 获取所有者类型。
     *
     * @return 字符串结果
     */
    public String getOwnerType() {
        return ownerType;
    }

    /**
     * 返回业务属性物理编码；该编码只允许在 user-center 动态适配器内使用。
     *
     * @return 字符串结果
     */
    public String getPhysicalFieldCode() {
        return physicalFieldCode;
    }

    /**
     * 获取Entity名称。
     *
     * @return 字符串结果
     */
    public String getEntityName() {
        return entityName;
    }

    /**
     * 获取字段名称。
     *
     * @return 字符串结果
     */
    public String getFieldName() {
        return fieldName;
    }

    /**
     * 返回保护字段编码；该编码用于投影表 field_code 和 SDK descriptor。
     *
     * @return 字符串结果
     */
    public String getFieldCode() {
        return fieldCode;
    }

    /**
     * 获取用途。
     *
     * @return 字符串结果
     */
    public String getPurpose() {
        return purpose;
    }

    /**
     * 获取Normalizer。
     *
     * @return 字符串结果
     */
    public String getNormalizer() {
        return normalizer;
    }

    /**
     * 获取MaskRule。
     *
     * @return 字符串结果
     */
    public String getMaskRule() {
        return maskRule;
    }

    /**
     * 获取Index类型。
     *
     * @return 字符串结果
     */
    public String getIndexType() {
        return indexType;
    }

    /**
     * 返回仅包含通用保护元数据的 SDK descriptor，不暴露物理定位信息。
     *
     * @return 处理结果
     */
    public ProtectionDescriptor getDescriptor() {
        return descriptor;
    }
}
