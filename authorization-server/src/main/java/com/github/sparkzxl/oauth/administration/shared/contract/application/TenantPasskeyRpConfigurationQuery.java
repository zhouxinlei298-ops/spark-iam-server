package com.github.sparkzxl.oauth.administration.shared.contract.application;

import java.util.Optional;

/**
 * <p>
 * 租户PasskeyRP配置查询契约
 * </p>
 * <p>
 * 数据库是 RP 配置的唯一来源（Nacos {@code spark-iam.passkey.clients} 已退役）。实现负责
 * fail-closed：租户行缺失、未启用或取值未通过可信域校验时返回空，绝不返回半合法配置。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-18 00:00:00
 */
public interface TenantPasskeyRpConfigurationQuery {

    /**
     * 解析租户与客户端对应的已启用 RP 配置
     *
     * @param tenantId 租户 ID
     * @param clientId 客户端 ID（仅用于缓存分键与展示，配置按租户一行）
     * @return 已通过校验的 RP 配置快照
     */
    Optional<PasskeyRpConfigurationSnapshot> resolve(String tenantId, String clientId);
}
