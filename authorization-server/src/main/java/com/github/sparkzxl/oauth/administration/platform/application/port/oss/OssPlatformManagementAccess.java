package com.github.sparkzxl.oauth.administration.platform.application.port.oss;

/**
 * OSS全局管理权限端口，不能由浏览器提交的租户、角色或主体代替认证上下文。
 *
 * @author zhouxinlei
 * @since 2026-10-06
 */
public interface OssPlatformManagementAccess {

    /**
     * 按BFF租户切换规则校验管理身份并返回可信操作主体。
     *
     * @return 符合租户切换管理规则的可信操作主体标识
     */
    String requiredActor();
}
