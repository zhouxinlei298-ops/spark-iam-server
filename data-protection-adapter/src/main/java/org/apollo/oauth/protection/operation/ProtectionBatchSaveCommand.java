package org.apollo.oauth.protection.operation;

import java.util.List;

/**
 * 统一保护批量保存命令。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-13
 */
public interface ProtectionBatchSaveCommand {

    List<?> getEntities();

    String getTenantId();

    String getOwnerType();

    ProtectionWritePlan planFor(Object entity);
}
