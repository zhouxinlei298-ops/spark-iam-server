package com.github.sparkzxl.oauth.administration.platform.domain.model.oss;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 平台OSS存储配置管理查询条件。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
@Data
@Accessors(chain = true)
public class OssStorageConfigQuery {

    /**
     * 模糊匹配的配置名称。
     */
    private String name;

    /**
     * 精确匹配的固定客户端编码。
     */
    private String clientId;

    /**
     * 精确匹配的OSS用途编码。
     */
    private String purpose;

    /**
     * 精确匹配的供应商类型编码。
     */
    private String clientType;
}
