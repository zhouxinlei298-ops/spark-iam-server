package org.apollo.oauth.administration.shared.contract.sociallogin;

/**
 * principal 拥有的社交自动注册写入能力，consumer: IAM social。
 * <p>调用者必须先取得可信提供者配置并确认自动注册允许；tenantId 来自该配置。
 * 同步完成受保护写入后才返回主体摘要，保存或保护失败直接抛出异常，不伪造身份。
 */
public interface SocialUserRegistrationPort {
    SocialRegisteredUserSnapshot register(SocialUserRegistrationCommand command);
}
