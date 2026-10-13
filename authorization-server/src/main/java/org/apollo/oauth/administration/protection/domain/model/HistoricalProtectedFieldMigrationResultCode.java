package org.apollo.oauth.administration.protection.domain.model;

/**
 * 历史受保护字段迁移隔离结果码。所有值都是稳定的非敏感审计代码。
 *
 * @author zhouxinlei
 * @since 2026-09-27
 */
public enum HistoricalProtectedFieldMigrationResultCode {

    /**
     * 历史密钥物料不可恢复；必须停止重试并保留业务密文与旧投影。
     */
    KEY_MATERIAL_UNAVAILABLE,

    /**
     * 当前 ADP 密文存在，但对应保护投影缺失。
     */
    CURRENT_ADP_PROJECTION_MISSING,

    /**
     * 当前 ADP 密文在授权解密时被拒绝。
     */
    CURRENT_ADP_DECRYPT_FAILED,

    /**
     * 历史值既不是明文，也不是已识别的历史密文格式。
     */
    UNKNOWN_LEGACY_FORMAT,

    /**
     * 历史值带有脱敏特征，不能作为明文重保护。
     */
    UNKNOWN_HISTORICAL_FORMAT,

    /**
     * 无效历史明文已按人工修正流程清空。
     */
    INVALID_FORMAT_CLEARED,

    /**
     * 保护写入阶段发现历史值格式无效，并已按人工修正流程清空。
     */
    VALUE_FORMAT_INVALID_CLEARED
}
