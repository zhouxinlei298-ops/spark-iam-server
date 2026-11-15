package com.github.sparkzxl.oauth.administration.platform.domain.model;

/**
 * <p>
 * 历史受保护字段值来源
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-12 10:35:00
 */
public enum LegacyValueSource {

    /**
     * SaaS 环境的历史字段值以明文存储，迁移时直接执行保护写入。
     */
    PLAINTEXT,

    /**
     * 私有化环境的历史字段值使用 UcsDB 加密，迁移前需调用 UcsDB 解密。
     */
    UCSDB,

    /**
     * 版本 N 重算场景：业务列已是 ADP Envelope，解密后按当前策略重新保护并生成新索引。
     */
    ENVELOPE
}
