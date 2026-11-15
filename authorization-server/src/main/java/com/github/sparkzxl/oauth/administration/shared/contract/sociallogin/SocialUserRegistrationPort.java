package com.github.sparkzxl.oauth.administration.shared.contract.sociallogin;

/**
 * <p>
 * 社交登录自动注册端口。
 * </p>
 *
 * <p>principal 拥有用户注册写入能力，consumer: IAM social。
 * 调用者必须先取得可信提供者配置并确认自动注册允许；tenantId 来自该配置。
 * 同步完成受保护写入后才返回主体摘要，保存或保护失败直接抛出异常，不伪造身份。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-18
 * @see com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter.SocialUserRegistrationAdapter
 */
public interface SocialUserRegistrationPort {

    /**
     * 创建社交登录自动注册用户。
     *
     * @param command 可信提供者上下文中的注册命令
     * @return 已注册用户的最小主体摘要
     * @throws IllegalStateException 用户保存、保护写入或注册事务失败时抛出
     */
    SocialRegisteredUserSnapshot register(SocialUserRegistrationCommand command);
}
