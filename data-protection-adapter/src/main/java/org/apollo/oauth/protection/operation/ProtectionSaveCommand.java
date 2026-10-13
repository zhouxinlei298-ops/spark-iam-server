package org.apollo.oauth.protection.operation;

/**
 * 统一保护保存命令。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-13
 */
public interface ProtectionSaveCommand {

    Object getEntity();

    String getTenantId();

    String getOwnerType();

    Long getOwnerId();
}
