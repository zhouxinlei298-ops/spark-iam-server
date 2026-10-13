package org.apollo.oauth.protection.operation;

/**
 * 统一保护删除命令。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-13
 */
public interface ProtectionDeleteCommand {

    String getTenantId();

    String getOwnerType();

    Long getOwnerId();
}
