package org.apollo.oauth.administration.shared.contract.identity;

/**
 * 用户详情不存在或不可用。
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-07
 */
public class UserProfileNotFoundException extends RuntimeException {

    /**
     * UserProfileNotFoundException构造器。
     *
     */
    public UserProfileNotFoundException() {
        super("USER_PROFILE_NOT_FOUND");
    }
}
