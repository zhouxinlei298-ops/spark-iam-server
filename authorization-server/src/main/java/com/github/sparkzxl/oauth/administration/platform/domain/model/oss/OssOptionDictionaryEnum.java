package com.github.sparkzxl.oauth.administration.platform.domain.model.oss;

import lombok.Getter;

/**
 * 平台OSS管理选项的数据字典类型；业务编码不硬编码到管理页面。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Getter
public enum OssOptionDictionaryEnum {

    /**
     * 用途展示目录。
     */
    PURPOSE(OssPurposeEnum.DICTIONARY_TYPE, "用途"),

    /**
     * 供应商类型展示目录。
     */
    CLIENT_TYPE("oss_client_type", "供应商类型"),

    /**
     * 消费服务展示目录，分发仍受部署允许范围约束。
     */
    SERVICE("oss_service_code", "消费服务");

    private final String type;

    private final String description;

    OssOptionDictionaryEnum(String type, String description) {
        this.type = type;
        this.description = description;
    }

}
