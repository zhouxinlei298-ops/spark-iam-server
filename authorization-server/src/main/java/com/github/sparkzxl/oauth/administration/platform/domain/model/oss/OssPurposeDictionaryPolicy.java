package com.github.sparkzxl.oauth.administration.platform.domain.model.oss;

import java.util.Objects;

/**
 * 保护内置OSS用途字典的编码身份，允许调整展示信息及启停状态。
 *
 * @author zhouxinlei
 * @since 2026-10-06
 */
public final class OssPurposeDictionaryPolicy {

    private OssPurposeDictionaryPolicy() {
    }

    /**
     * 判断类别是否承载内置用途。
     *
     * @param dataType 字典类别
     * @return 是否为内置OSS用途类别
     */
    public static boolean isProtected(String dataType) {
        return OssPurposeEnum.DICTIONARY_TYPE.equals(dataType);
    }

    /**
     * 普通新增及导入不能创建内置类别或用途项。
     *
     * @param dataType 待新增的类别
     */
    public static void assertCreatable(String dataType) {
        if (isProtected(dataType)) {
            throw new IllegalArgumentException("系统内置OSS用途仅能通过受控迁移初始化");
        }
    }

    /**
     * 校验用途身份不变；空更新字段表示保留已有值。
     *
     * @param originalType  原字典类别
     * @param originalCode  原用途编码
     * @param originalValue 原用途值
     * @param updatedType   新类别
     * @param updatedCode   新编码
     * @param updatedValue  新用途值
     */
    public static void assertIdentityUnchanged(
            String originalType,
            String originalCode,
            String originalValue,
            String updatedType,
            String updatedCode,
            String updatedValue) {
        if (!isProtected(originalType) && isProtected(updatedType)) {
            assertCreatable(updatedType);
        }
        if (isProtected(originalType)
                && (changed(originalType, updatedType)
                || changed(originalCode, updatedCode)
                || changed(originalValue, updatedValue))) {
            throw new IllegalArgumentException("系统内置OSS用途编码和用途值不可修改");
        }
    }

    /**
     * 删除用途项或整个分类均须保留内置用途身份。
     *
     * @param dataType 待删除的类别
     */
    public static void assertDeletable(String dataType) {
        if (isProtected(dataType)) {
            throw new IllegalArgumentException("系统内置OSS用途不可删除，可调整展示或禁用新建绑定");
        }
    }

    private static boolean changed(String original, String updated) {
        return updated != null && !Objects.equals(original, updated);
    }
}
