package com.github.sparkzxl.oauth.administration.platform.domain.model.oss;

/**
 * 文件存储用途的固定编码，展示名称由数据字典维护。
 *
 * @author zhouxinlei
 * @since 2026-10-06
 */
public enum OssPurposeEnum {

    /**
     * 审计归档，仅预留存储用途，不启动归档业务。
     */
    AUDIT_ARCHIVE,
    /**
     * 历史审计查询结果，仅预留存储用途。
     */
    AUDIT_QUERY_RESULT,
    /**
     * 已有业务附件。
     */
    BUSINESS_ATTACHMENT,
    /**
     * 公共资源用途，不代表存储桶公开。
     */
    PUBLIC_ASSET;

    /**
     * 展示信息使用的系统字典类别。
     */
    public static final String DICTIONARY_TYPE = "oss_purpose";

    /**
     * 解析固定用途编码，未知编码拒绝使用。
     *
     * @param code 用途编码
     * @return 对应的用途
     */
    public static OssPurposeEnum fromCode(String code) {
        if (code == null) {
            throw new IllegalArgumentException("OSS用途不能为空");
        }
        try {
            return valueOf(code);
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("不支持的OSS用途编码");
        }
    }
}
