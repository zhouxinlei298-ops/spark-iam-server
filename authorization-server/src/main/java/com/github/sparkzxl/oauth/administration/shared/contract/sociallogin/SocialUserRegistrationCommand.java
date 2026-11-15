package com.github.sparkzxl.oauth.administration.shared.contract.sociallogin;

import lombok.Value;
import lombok.Builder;
import lombok.ToString;

/**
 * principal 数据所有权；IAM social 消费的不可变注册契约，不包含密码或 Entity。
 *
 * @author zhouxinlei
 * @since 2026-10-23
 */
@Value
@Builder
@ToString(onlyExplicitlyIncluded = true)
public class SocialUserRegistrationCommand {
    String tenantId;
    String username;
    String displayName;
    String email;
    String phoneNumber;
    String avatarUrl;
    String rbacModel;
    String userType;
}
